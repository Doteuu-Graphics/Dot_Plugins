package com.doteuu.maintenance.logic;

public enum Kind {
    SCHEDULED("scheduled", "정기 점검"),
    EMERGENCY("emergency", "긴급 점검");

    public final String id;
    public final String label;

    Kind(String id, String label) {
        this.id = id;
        this.label = label;
    }

    static Kind of(String id) {
        return EMERGENCY.id.equals(id) ? EMERGENCY : SCHEDULED;
    }
}
