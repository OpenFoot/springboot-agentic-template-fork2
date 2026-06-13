package com.example.taskmanager.exception;

public class DuplicateLabelNameException extends RuntimeException {

    public DuplicateLabelNameException(String name) {
        super("Label already exists with name: " + name);
    }
}
