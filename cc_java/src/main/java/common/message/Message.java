package common.message;

import common.payloads.Payload;

/**
 * Mensagem genérica do protocolo.
 * Contém tipo, identificação do rover, número de sequência e payload.
 */
public class Message<T extends Payload> implements Payload {
    public MessageType type;
    public int roverId;
    public int seq;
    public T payload;

    public Message() {
    }

    public Message(MessageType type, int roverId, int seq, T payload) {
        this.type = type;
        this.roverId = roverId;
        this.seq = seq;
        this.payload = payload;
    }

    @Override
    public byte[] serialize() {
        byte[] payloadBytes = payload.serialize();
        byte[] data = new byte[12 + payloadBytes.length];
        
        writeInt(type.getCode(), data, 0);
        writeInt(roverId, data, 4);
        writeInt(seq, data, 8);
        System.arraycopy(payloadBytes, 0, data, 12, payloadBytes.length);
        
        return data;
    }

    /**
     * Método vazio para compatibilidade com interface Payload.
     * Use deserialize(byte[], T) em vez deste.
     */
    @Override
    public void deserialize(byte[] data) {
        // Não usado - use deserialize(byte[], T payloadInstance)
    }

    /**
     * Desserializa uma mensagem com uma instância de payload fornecida.
     * 
     * @param data Dados binários da mensagem
     * @param payloadInstance Instância do tipo correto de payload
     */
    public void deserialize(byte[] data, T payloadInstance) {
        System.out.println("[Message] Desserializando mensagem... " + 
                         payloadInstance.getClass().getSimpleName());
        int p = 0;

        // Leitura de Tipo (4 bytes)
        int typeCode = readInt(data, p);
        p += 4;
        this.type = MessageType.fromCode(typeCode);

        // Leitura de ID (4 bytes)
        this.roverId = readInt(data, p);
        p += 4;

        // Leitura de Seq (4 bytes)
        this.seq = readInt(data, p);
        p += 4;

        // Leitura de Payload (restantes bytes)
        int payloadLen = data.length - p;
        if (payloadLen < 0) {
            throw new IllegalArgumentException("Mensagem truncada, payloadLen < 0");
        }

        byte[] payloadBytes = new byte[payloadLen];
        System.arraycopy(data, p, payloadBytes, 0, payloadLen);

        this.payload = payloadInstance;
        this.payload.deserialize(payloadBytes);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();

        sb.append("Message{");
        sb.append("type=").append(type);
        sb.append(", roverId=").append(roverId);
        sb.append(", seq=").append(seq);
        sb.append(", payload=");

        if (payload != null) {
            String payloadStr = payload.toString();
            if (payloadStr == null || payloadStr.startsWith(Object.class.getName())) {
                sb.append(payload.getClass().getSimpleName());
            } else {
                sb.append(payloadStr);
            }
        } else {
            sb.append("null");
        }

        sb.append("}");
        return sb.toString();
    }
}

