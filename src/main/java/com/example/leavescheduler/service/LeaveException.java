package com.example.leavescheduler.service;

/** A business-rule violation shown to the user as a friendly message. */
public class LeaveException extends RuntimeException {
    public LeaveException(String message) {
        super(message);
    }
}
