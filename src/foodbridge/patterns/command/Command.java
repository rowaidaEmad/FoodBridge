package foodbridge.patterns.command;

// command pattern : command interface

public interface Command {

    void execute();
    void undo();

    //for audit
    String getName();
    String getDescription();

    default boolean isUndoable() {
        return true;
    }
}
