package com.arnestyles.client.mods;

import com.mojang.text2speech.Narrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

/**
 * Narrator-Fix: Die Sprachausgabe (Windows SAPI ueber text2speech) arbeitet blockierend. Vanilla ruft sie auf dem
 * Render-Thread auf, darum haengt das Spiel kurz, sobald ein Menue geoeffnet wird und der Narrator den Titel vorliest
 * (MC-263969: "Narrator generates lag spikes").
 *
 * <p>Hier laeuft der echte Narrator komplett auf einem eigenen Thread: Erzeugen, Sprechen, Abbrechen und Beenden.
 * Ein einziger Thread, damit die nativen (COM-)Aufrufe immer aus demselben Thread kommen wie beim Erzeugen.
 * Der Render-Thread legt nur noch Auftraege in eine Warteschlange und wartet nie auf die Sprachausgabe.
 *
 * <p>Der Wrapper ist ein {@link Proxy}, damit er nicht von den genauen Methoden-Signaturen der text2speech-Version
 * abhaengt (die aendern sich zwischen Minecraft-Versionen).
 */
public final class AsyncNarrator implements InvocationHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("ArneTweaks Narrator");
    /** Wie lange beim Beenden hoechstens auf den Narrator-Thread gewartet wird. */
    private static final long DESTROY_TIMEOUT_MS = 1000;
    /** Ab dieser Dauer wird ein Narrator-Aufruf im Log vermerkt. */
    private static final long SLOW_CALL_MS = 30;

    private final LinkedBlockingDeque<Runnable> queue = new LinkedBlockingDeque<>();
    private final Narrator delegate;
    /** Zuletzt bekannter Wert von active(); wird vom Narrator-Thread aktualisiert, damit der Render-Thread nie wartet. */
    private volatile boolean active;
    private Method activeMethod;

    private AsyncNarrator(Callable<Narrator> factory) throws Exception {
        Thread thread = new Thread(this::loop, "ArneTweaks Narrator");
        thread.setDaemon(true);
        thread.start();
        // Erzeugen auf dem Narrator-Thread (einmalig beim Spielstart, darauf darf gewartet werden).
        FutureTask<Narrator> create = new FutureTask<>(factory);
        queue.add(create);
        this.delegate = create.get();
        try {
            this.activeMethod = Narrator.class.getMethod("active");
        } catch (NoSuchMethodException e) {
            this.activeMethod = null;
        }
        FutureTask<Boolean> first = new FutureTask<>(this::readActive);
        queue.add(first);
        this.active = first.get();
    }

    /**
     * Erzeugt den Narrator ueber {@code factory} auf einem eigenen Thread und gibt einen Wrapper zurueck.
     * Geht dabei etwas schief, wird der Narrator wie in Vanilla direkt erzeugt.
     */
    public static Narrator wrap(Callable<Narrator> factory) {
        try {
            AsyncNarrator handler = new AsyncNarrator(factory);
            LOGGER.info("Narrator laeuft im Hintergrund-Thread ({}, aktiv: {})", handler.delegate.getClass().getSimpleName(), handler.active);
            return (Narrator) Proxy.newProxyInstance(Narrator.class.getClassLoader(), new Class<?>[]{Narrator.class}, handler);
        } catch (Throwable t) {
            LOGGER.warn("Narrator konnte nicht im Hintergrund gestartet werden, nutze Vanilla-Verhalten", t);
            try {
                return factory.call();
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** True, wenn der Narrator schon von uns verpackt ist. */
    public static boolean isWrapped(Narrator narrator) {
        return Proxy.isProxyClass(narrator.getClass()) && Proxy.getInvocationHandler(narrator) instanceof AsyncNarrator;
    }

    private void loop() {
        while (true) {
            Runnable task;
            try {
                task = queue.take();
            } catch (InterruptedException e) {
                return;
            }
            try {
                task.run();
            } catch (Throwable t) {
                LOGGER.warn("Fehler im Narrator", t);
            }
        }
    }

    private boolean readActive() {
        if (activeMethod == null) {
            return true;
        }
        try {
            return (Boolean) activeMethod.invoke(delegate);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if (method.getDeclaringClass() == Object.class) {
            return switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                default -> "AsyncNarrator[" + delegate + "]";
            };
        }
        String name = method.getName();
        if (name.equals("active") && method.getParameterCount() == 0) {
            return active;
        }
        if (method.getReturnType() == void.class && !name.equals("destroy")) {
            // say/clear: nur einreihen. Bei clear oder "say mit Unterbrechen" sind aeltere, noch nicht
            // gesprochene Texte ueberholt; die fliegen raus, damit sich keine Warteschlange aufstaut.
            if (name.equals("clear") || (name.equals("say") && args != null && args.length > 1 && Boolean.TRUE.equals(args[1]))) {
                queue.clear();
            }
            queue.add(() -> {
                try {
                    call(method, args);
                } catch (Exception e) {
                    LOGGER.warn("Fehler im Narrator ({})", name, e);
                }
                active = readActive();
            });
            return null;
        }
        // Alles andere (destroy, unbekannte Methoden mit Rueckgabewert) synchron auf dem Narrator-Thread,
        // damit das Verhalten wie in Vanilla bleibt.
        FutureTask<Object> task = new FutureTask<>(() -> call(method, args));
        if (name.equals("destroy")) {
            queue.clear();
            queue.add(task);
            try {
                return task.get(DESTROY_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            } catch (java.util.concurrent.TimeoutException | java.util.concurrent.ExecutionException e) {
                return null;
            }
        }
        queue.add(task);
        try {
            return task.get();
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause();
        }
    }

    private Object call(Method method, Object[] args) throws Exception {
        long start = System.nanoTime();
        try {
            return method.invoke(delegate, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception ex) {
                throw ex;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw e;
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000L;
            if (ms >= SLOW_CALL_MS) {
                // Zeigt im Log, dass die Sprachausgabe selbst so lange braucht (frueher auf dem Render-Thread)
                LOGGER.info("Narrator.{} hat {} ms gebraucht (im Hintergrund, das Spiel laeuft weiter)", method.getName(), ms);
            }
        }
    }
}
