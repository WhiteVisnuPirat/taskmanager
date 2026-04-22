package com.taskmanager.enums;

public enum TaskStatus {
    PENDING("Ожидает"),
    IN_PROGRESS("В работе"),
    DONE("Готово");

    private final String displayName;

    TaskStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}