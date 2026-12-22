package foodbridge.views.donor;

import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.JDialog;
import javax.swing.SwingWorker;

import foodbridge.views.Dialogs;

/**
 * Runs a controller call off the Swing event thread for a donor dialog (the dialogs are modal JDialogs, so they
 * cannot extend ModuleView). While it runs the dialog's controls are disabled and the wait cursor is shown;
 * afterwards they get their previous state back. A second task started while one is running is ignored.
 */
final class DialogTask {
    private final JDialog dialog;
    private boolean busy;

    DialogTask(JDialog dialog) {
        this.dialog = dialog;
    }

    /** operation runs on a worker thread; onSuccess and onFailure run on the event thread. */
    <T> void run(Supplier<T> operation, Consumer<T> onSuccess, Consumer<Throwable> onFailure) {
        if (busy) {
            return;
        }
        busy = true;
        Map<Component, Boolean> enabled = new LinkedHashMap<>();
        disable(dialog.getContentPane(), enabled);
        dialog.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return operation.get();
            }

            @Override
            protected void done() {
                enabled.forEach(Component::setEnabled);
                busy = false;
                dialog.setCursor(Cursor.getDefaultCursor());
                if (!dialog.isDisplayable()) {
                    return;
                }
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    onFailure.accept(e.getCause());
                } catch (RuntimeException e) {
                    onFailure.accept(e);
                }
            }
        }.execute();
    }

    /** Same as run, with the error shown in a dialog titled title. */
    <T> void run(String title, Supplier<T> operation, Consumer<T> onSuccess) {
        run(operation, onSuccess, error -> Dialogs.error(dialog, title, error.getMessage()));
    }

    private static void disable(Component component, Map<Component, Boolean> enabled) {
        enabled.put(component, component.isEnabled());
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                disable(child, enabled);
            }
        }
        component.setEnabled(false);
    }
}
