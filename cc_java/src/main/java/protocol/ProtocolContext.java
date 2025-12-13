package protocol;

import java. io.IOException;
import java.net. InetSocketAddress;
import java.util. Map;
import java. util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import common.Config;
import common.message. Message;
import common.message.MessageType;
import common.payloads.AckPayload;
import common.payloads.Payload;
import transport.Transport;
import transport.Transport.ReceivedMessage;

/**
 * Contexto do protocolo com envio confiável (ACKs e retransmissões)
 */
public class ProtocolContext {

    private final Transport transport;
    private final int ackTimeoutMs;
    private final int maxRetries;
    private int nextSeq;

    // Fila de mensagens para o loop principal (NÃO inclui ACKs)
    private final BlockingQueue<ReceivedMessage> messageQueue;
    
    // ACKs pendentes: chave "TIPO-seq" -> fila para entregar o ACK
    private final Map<String, BlockingQueue<Boolean>> pendingAcks;
    
    // Thread de receção dedicada
    private final Thread receiverThread;
    private volatile boolean running;

    public ProtocolContext(Transport transport, int ackTimeoutSec, int maxRetries) {
        this.transport = transport;
        this. ackTimeoutMs = ackTimeoutSec * 1000;
        this.maxRetries = maxRetries;
        this.nextSeq = Config.INITIAL_SEQUENCE;
        
        this.messageQueue = new LinkedBlockingQueue<>();
        this.pendingAcks = new ConcurrentHashMap<>();
        
        // Iniciar thread de receção
        this.running = true;
        this.receiverThread = new Thread(this::receiveLoop, "Protocol-Receiver");
        this.receiverThread.start();
    }

    /**
     * Thread dedicada para receber TODAS as mensagens e distribuir
     */
    private void receiveLoop() {
        System.out.println("[Protocol] Receiver thread iniciada");
        while (running) {
            try {
                ReceivedMessage received = transport.receive(500);
                if (received == null) continue;
    
                System.out.println("[Protocol] 📨 Recebido: " + received.message. type + 
                                 " de " + received.sender);
    
                if (received. message.type == MessageType.MSG_ACK) {
                    // ACK explícito
                    AckPayload ack = (AckPayload) received.message.payload;
                    String key = ack.refType + "-" + ack.refId;
                    
                    BlockingQueue<Boolean> ackQueue = pendingAcks.get(key);
                    if (ackQueue != null) {
                        ackQueue.offer(true);
                        System.out.println("[Protocol] ✓ ACK entregue para " + key);
                    }
                } else if (received.message. type == MessageType. MSG_ASSIGN_MISSION) {
                    // message ASSIGN_MISSION = ACK implícito para REQUEST_MISSION
                    String key = "MSG_REQUEST_MISSION-" + 1;  // seq do request
                    BlockingQueue<Boolean> ackQueue = pendingAcks.get(key);
                    if (ackQueue != null) {
                        ackQueue.offer(true);
                        System.out.println("[Protocol] ✓ ACK implícito (ASSIGN_MISSION recebido)");
                    }
                    // Também coloca na fila para processar
                    messageQueue.offer(received);
                } else {
                    messageQueue.offer(received);
                }
            } catch (IOException e) {
                if (running) {
                    System.err. println("[Protocol] Erro na receção: " + e.getMessage());
                }
            }
        }
    }

    public synchronized int getNextSeq() {
        return nextSeq++;
    }

    /**
     * Recebe mensagem da fila (usado pelo loop principal)
     */
    public ReceivedMessage receive(int timeoutMs) throws IOException {
        try {
            if (timeoutMs < 0) {
                return messageQueue.take();
            }
            return messageQueue.poll(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    public void send(Message<? extends Payload> msg, InetSocketAddress dest) throws IOException {
        transport.send(msg, dest);
    }

    public void sendAckForMessage(Message<?  extends Payload> msg, InetSocketAddress sender, 
                                   int roverId, int seqToSend) throws IOException {
        if (msg.type == MessageType.MSG_ACK) return;

        AckPayload ackPayload = new AckPayload();
        ackPayload.refType = msg.type;
        ackPayload.refId = msg.seq;

        Message<AckPayload> ackMsg = new Message<>(
                MessageType.MSG_ACK, roverId, seqToSend, ackPayload);

        transport.send(ackMsg, sender);
        System.out.printf("[Protocol] ACK enviado (refType=%s, refId=%d)%n",
                ackPayload. refType, ackPayload.refId);
    }

    /**
    * Envio confiável - continua a tentar mesmo com erros de rede
     */
   public boolean reliableSend(Message<? extends Payload> msg, InetSocketAddress dest, 
                                boolean waitAck) throws IOException {
        if (! waitAck) {
            transport.send(msg, dest);
            return true;
        }

        String ackKey = msg.type + "-" + msg.seq;
        BlockingQueue<Boolean> ackQueue = new LinkedBlockingQueue<>();
        pendingAcks. put(ackKey, ackQueue);

        int retries = 0;

        try {
            while (retries < maxRetries) {
            retries++;

            // Tentar enviar, mas continuar mesmo se falhar
            try {
                transport. send(msg, dest);
                System.out.printf("[Protocol] Enviando %s (seq=%d), tentativa %d/%d%n",
                msg.type, msg.seq, retries, maxRetries);
            } catch (IOException e) {
                System.err. printf("[Protocol] Erro no envio (tentativa %d/%d): %s%n", 
                retries, maxRetries, e.getMessage());

                // Esperar um pouco antes de tentar novamente
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
                continue;  // ← Continua para a próxima tentativa
            }

            // Esperar ACK na fila
            try {
                Boolean ackReceived = ackQueue.poll(ackTimeoutMs, TimeUnit.MILLISECONDS);

                if (ackReceived != null && ackReceived) {
                    System.out.println("[Protocol] ✓ ACK recebido");
                    return true;
                }
            } catch (InterruptedException e) {
                Thread. currentThread().interrupt();
                break;
            }

            if (retries < maxRetries) {
                System.out. printf("[Protocol] Timeout, reenvio %d/%d%n", retries + 1, maxRetries);
            }
        }

        System.out. printf("[Protocol] FALHA: ACK não recebido após %d tentativas%n", maxRetries);
        return false;

        } finally {
            pendingAcks.remove(ackKey);
        }
    }

    public void close() {
        running = false;
        receiverThread.interrupt();
        try {
            receiverThread.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        transport. close();
        System.out.println("[Protocol] Fechado");
    }
}