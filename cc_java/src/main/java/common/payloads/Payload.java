package common.payloads;

import java.nio.ByteBuffer;

public interface Payload {
    /** Escreve os dados do payload no buffer */
    void serialize(ByteBuffer buffer);

    /** Lê os dados do payload do buffer */
    void deserialize(ByteBuffer buffer);
}
