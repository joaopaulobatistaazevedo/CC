package common.payloads;

/**
 * Interface para payloads de mensagens que fornece métodos de escrita e leitura de bytes.
 * Implementações fornecem métodos de serialização e desserialização.
 */
public interface Payload {
    /** Escreve os dados do payload no buffer */
    byte[] serialize();

    /** Lê os dados do payload do buffer */
    void deserialize(byte[] data);

    default void writeInt(int v, byte[] arr, int p) {
        arr[p]   = (byte)(v >>> 24);
        arr[p+1] = (byte)(v >>> 16);
        arr[p+2] = (byte)(v >>> 8);
        arr[p+3] = (byte)(v);
    }

    default void writeFloat(float v, byte[] arr, int p) {
        int bits = Float.floatToIntBits(v);
        writeInt(bits, arr, p);
    }

    default void writeLong(long v, byte[] arr, int p) {
        arr[p]   = (byte)(v >>> 56);
        arr[p+1] = (byte)(v >>> 48);
        arr[p+2] = (byte)(v >>> 40);
        arr[p+3] = (byte)(v >>> 32);
        arr[p+4] = (byte)(v >>> 24);
        arr[p+5] = (byte)(v >>> 16);
        arr[p+6] = (byte)(v >>> 8);
        arr[p+7] = (byte)(v);
    }

    default int readInt(byte[] arr, int p) {
        return ((arr[p]   & 0xFF) << 24) |
            ((arr[p+1] & 0xFF) << 16) |
            ((arr[p+2] & 0xFF) << 8)  |
            ((arr[p+3] & 0xFF));
    }

    default float readFloat(byte[] arr, int p) {
        int bits = readInt(arr, p);
        return Float.intBitsToFloat(bits);
    }

    default long readLong(byte[] arr, int p) {
        return ((long)(arr[p]   & 0xFF) << 56) |
            ((long)(arr[p+1] & 0xFF) << 48) |
            ((long)(arr[p+2] & 0xFF) << 40) |
            ((long)(arr[p+3] & 0xFF) << 32) |
            ((long)(arr[p+4] & 0xFF) << 24) |
            ((long)(arr[p+5] & 0xFF) << 16) |
            ((long)(arr[p+6] & 0xFF) << 8 ) |
            ((long)(arr[p+7] & 0xFF));
    }
}