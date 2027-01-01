package com.doteuu.dotchat.logic;

/** What a chat message is. The order is part of the payload format: only ever add at the end. */
public enum Kind {
    PUBLIC,
    WHISPER,
    NOTICE
}
