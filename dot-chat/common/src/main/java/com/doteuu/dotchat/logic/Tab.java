package com.doteuu.dotchat.logic;

public enum Tab {
    ALL,
    WHISPER,
    NOTICE;

    /** @param onlyPublic the first tab leaves out what the other two show */
    public boolean shows(Kind kind, boolean onlyPublic) {
        return switch (this) {
            case ALL -> !onlyPublic || kind == Kind.PUBLIC;
            case WHISPER -> kind == Kind.WHISPER;
            case NOTICE -> kind == Kind.NOTICE;
        };
    }
}
