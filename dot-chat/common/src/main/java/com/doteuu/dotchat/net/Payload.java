package com.doteuu.dotchat.net;

import com.doteuu.dotchat.logic.Fingerprint;
import com.doteuu.dotchat.logic.Kind;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.UUID;

/**
 * Everything that travels on the channel {@value #CHANNEL}. Numbers are big-endian.
 * <pre>
 * byte version   always {@value #VERSION} in this format; anything else is ignored
 * byte type      0 = hello, 1 = hint
 * hello          nothing more. The client sends it once it can, the server answers with one
 * hint           byte kind (0 public, 1 whisper, 2 notice), byte hasSender, [16 bytes sender],
 *                unsigned short length and long hash of the typed words (see Fingerprint)
 * </pre>
 * Bytes after the known ones are skipped, so fields can be added later without a new version.
 */
public sealed interface Payload {
    String NAMESPACE = "dot_chat";
    String PATH = "main";
    String CHANNEL = NAMESPACE + ":" + PATH;
    byte VERSION = 1;

    record Hello() implements Payload {
    }

    /** "A message with these words is coming, and this is what it is." */
    record Hint(Kind kind, UUID sender, Fingerprint text) implements Payload {
    }

    default byte[] encode() {
        ByteBuffer out = ByteBuffer.allocate(40);
        out.put(VERSION);
        if (this instanceof Hint hint) {
            out.put((byte) 1).put((byte) hint.kind.ordinal());
            out.put((byte) (hint.sender == null ? 0 : 1));
            if (hint.sender != null) {
                out.putLong(hint.sender.getMostSignificantBits()).putLong(hint.sender.getLeastSignificantBits());
            }
            out.putShort((short) hint.text.length()).putLong(hint.text.hash());
        } else {
            out.put((byte) 0);
        }
        byte[] bytes = new byte[out.position()];
        out.flip().get(bytes);
        return bytes;
    }

    /** Empty when the bytes are not something this version understands. */
    static Optional<Payload> decode(byte[] bytes) {
        try {
            ByteBuffer in = ByteBuffer.wrap(bytes);
            if (in.get() != VERSION) {
                return Optional.empty();
            }
            switch (in.get()) {
                case 0:
                    return Optional.of(new Hello());
                case 1:
                    int kind = in.get();
                    if (kind < 0 || kind >= Kind.values().length) {
                        return Optional.empty();
                    }
                    UUID sender = in.get() == 0 ? null : new UUID(in.getLong(), in.getLong());
                    return Optional.of(new Hint(Kind.values()[kind], sender,
                        new Fingerprint(Short.toUnsignedInt(in.getShort()), in.getLong())));
                default:
                    return Optional.empty();
            }
        } catch (BufferUnderflowException e) {
            return Optional.empty();
        }
    }
}
