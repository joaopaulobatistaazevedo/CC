package protocol;

import common.MessageFormat.*;
import transport.Transport;
import transport.Transport.ReceivedMessage;
import common.payloads.AckPayload;
import common.payloads.Payload;

import java.io.IOException;
import java.net.InetSocketAddress;

/**
 * Contexto do protocolo com envio confiável (ACKs e retransmissões)
 */
public class ProtocolContext {

    private final Transport transport;
    private final int ackTimeoutMs;
    private final int maxRetries;

    public ProtocolContext(Transport transport, int ackTimeoutSec, int maxRetries) {
        this.transport = transport;
        this.ackTimeoutMs = ackTimeoutSec * 1000;
        this.maxRetries = maxRetries;
    }

    /**
     * Recebe mensagem através do transport
     */
    public Transport.ReceivedMessage receive(int timeoutMs) throws IOException {
        return transport.receive(timeoutMs);
    }

    public void send(Message<? extends Payload> msg, InetSocketAddress dest) throws IOException {
        transport.send(msg, dest);
    }

    /**
     * Envia ACK para uma mensagem recebida
     */
    public void sendAckForMessage(Message<? extends Payload> msg, InetSocketAddress sender, int roverId)
            throws IOException {

        if (msg.type == MessageType.MSG_ACK) {
            return; // ACKs não precisam de ACK
        }

        AckPayload ackPayload = new AckPayload();
        ackPayload.refType = msg.type;

        switch (msg.type) {
            case MSG_REQUEST_MISSION:
                ackPayload.refId = 0;
                break;
            case MSG_MISSION_PROGRESS:
                ackPayload.refId = msg.seq;
                break;
            case MSG_MISSION_COMPLETE:
                ackPayload.refId = msg.seq;
                break;
            case MSG_ASSIGN_MISSION:
                ackPayload.refId = msg.seq;
                break;
            default:
                return;
        }

        Message<AckPayload> ackMsg = new Message<>(
                MessageType.MSG_ACK,
                roverId,
                0,
                ackPayload);

        transport.send(ackMsg, sender);
        System.out.printf("[Protocol] ACK enviado para %s (refType=%s, refId=%d)%n",
                sender, ackPayload.refType, ackPayload.refId);
    }

    /**
     * Envia mensagem de forma confiável (com ACKs e retransmissões)
     */
    public boolean reliableSend(Message<? extends Payload> msg, InetSocketAddress dest, boolean waitAck)
            throws IOException {

        if (!waitAck) {
            transport.send(msg, dest);
            return true; // só envia uma vez
        }

        // Construir ACK esperado a partir da mensagem
        MessageType expectedRefType = msg.type;
        int expectedRefId = msg.seq;
        boolean checkRefId = true;

        int retries = 0;
        long lastSendTime;
        boolean ackReceived = false;

        // Primeiro envio
        transport.send(msg, dest);
        lastSendTime = System.currentTimeMillis();
        retries++;

        System.out.printf("[Protocol] Mensagem enviada (tipo=%s), aguardando ACK...%n",
                msg.type);

        while (!ackReceived && retries <= maxRetries) {
            long now = System.currentTimeMillis();
            int elapsed = (int) (now - lastSendTime);
            int remaining = ackTimeoutMs - elapsed;

            if (remaining <= 0) {
                if (retries < maxRetries) {
                    transport.send(msg, dest);
                    retries++;
                    lastSendTime = System.currentTimeMillis();
                    System.out.printf("[Protocol] Reenvio da mensagem (%d/%d)%n",
                            retries, maxRetries);
                    continue;
                } else {
                    System.out.printf("[Protocol] FALHA: ACK não recebido após %d tentativas%n",
                            maxRetries);
                    return false;
                }
            }

            ReceivedMessage received = transport.receive(remaining);

            if (received != null) {
                // Verificar origem
                if (!received.sender.equals(dest)) {
                    System.out.printf("[Protocol] Mensagem de origem inesperada: %s%n", received.sender);
                    continue;
                }

                if (received.message.type == MessageType.MSG_ACK) {
                    AckPayload ack = (AckPayload) received.message.payload;

                    boolean isOurAck = (ack.refType == expectedRefType);

                    if (checkRefId)
                        isOurAck = isOurAck && (ack.refId == expectedRefId);

                    if (isOurAck) {
                        ackReceived = true;
                        System.out.println("[Protocol] ACK recebido com sucesso!");
                    } else {
                        System.out.printf("[Protocol] ACK ignorado (refType=%s, refId=%d)%n",
                                ack.refType, ack.refId);
                    }
                } else {
                    System.out.printf("[Protocol] Mensagem inesperada durante espera: %s%n",
                            received.message.type);
                }
            }
        }

        return ackReceived;
    }

    /**
     * Fecha o protocolo e liberta recursos
     */
    public void close() {
        transport.close();
    }
}