package com.example.taskmanager.exception;

public class LabelAlreadyAttachedException extends RuntimeException {

    public LabelAlreadyAttachedException(Long taskId, Long labelId) {
        super("Label " + labelId + " is already attached to task " + taskId);
    }
}
