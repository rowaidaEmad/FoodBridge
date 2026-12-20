package foodbridge.views;

import java.awt.Dimension;
import java.awt.Window;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.JFrame;

/**
 * Central window registry preventing duplicate open windows, ensuring proper parent centering,
 * minimum dimensions, and clean disposal on logout.
 */
public final class WindowManager {
    private static final Map<String, View> OPEN_VIEWS = new LinkedHashMap<>();
    private static Window mainWindow;

    private WindowManager() {
    }

    public static void setMainWindow(Window window) {
        mainWindow = window;
    }

    public static Window getMainWindow() {
        if (mainWindow != null && mainWindow.isDisplayable()) {
            return mainWindow;
        }
        return null;
    }

    /**
     * Opens a cached ModuleView (re-focusing it if already open) or creates a new one if closed.
     */
    public static void openModule(String key, Supplier<ModuleView> factory, Runnable onBack) {
        View existing = OPEN_VIEWS.get(key);
        if (existing instanceof ModuleView module && module.isOpen()) {
            module.focus();
            return;
        }
        ModuleView created = factory.get();
        created.setOnBack(() -> {
            OPEN_VIEWS.remove(key);
            if (onBack != null) {
                onBack.run();
            }
        });
        OPEN_VIEWS.put(key, created);
        created.show();
    }

    /**
     * Opens a standalone View (non-ModuleView) ensuring no duplicate instances accumulate.
     */
    public static void openSingleton(String key, Supplier<View> factory) {
        View view = OPEN_VIEWS.computeIfAbsent(key, k -> factory.get());
        view.show();
    }

    /** Centers a window cleanly on the active parent (or screen if none). */
    public static void positionWindow(Window window, int width, int height, int minWidth, int minHeight) {
        window.setSize(width, height);
        window.setMinimumSize(new Dimension(minWidth, minHeight));
        Window parent = getMainWindow();
        if (parent != null && parent != window && parent.isVisible()) {
            window.setLocationRelativeTo(parent);
        } else {
            window.setLocationRelativeTo(null);
        }
    }

    /** Brings a frame back to front and un-minimizes it if iconified. */
    public static void bringToFront(JFrame frame) {
        if ((frame.getExtendedState() & JFrame.ICONIFIED) != 0) {
            frame.setExtendedState(frame.getExtendedState() & ~JFrame.ICONIFIED);
        }
        frame.setVisible(true);
        frame.toFront();
        frame.requestFocus();
    }

    /** Disposes every open screen and resets the registry (called on Logout). */
    public static void closeAllSessions(Window keep) {
        for (View view : OPEN_VIEWS.values()) {
            if (view instanceof ModuleView module) {
                module.close();
            }
        }
        OPEN_VIEWS.clear();
        mainWindow = null;
        for (Window window : Window.getWindows()) {
            if (window != keep) {
                window.dispose();
            }
        }
    }
}
