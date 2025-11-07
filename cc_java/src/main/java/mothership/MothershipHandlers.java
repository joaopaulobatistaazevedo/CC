package mothership;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

import common.MessageFormat.Message;
import common.MessageFormat.RoverCapability;
import common.payloads.AckPayload;
import common.payloads.MissionCompletePayload;
import common.payloads.MissionProgressPayload;
import common.payloads.RequestMissionPayload;
import mothership.MothershipContext.MessageHandler;
import mothership.RoverManager.RoverInfo;

/**
 * Handlers de mensagens da Nave-Mãe
 */
public class MothershipHandlers {

    /**
     * Handler para pedidos de missão
     */
    public static class RequestMissionHandler implements MessageHandler<RequestMissionPayload> {

        @Override
        public void handle(MothershipContext ctx, Message<RequestMissionPayload> msg, InetSocketAddress sender)
                throws IOException {

            RequestMissionPayload payload = msg.payload;
            if (payload == null) {
                System.err.println("[Nave-Mãe] Payload vazio na mensagem de RequestMission.");
                return;
            }

            int roverId = msg.roverId;
            RoverInfo rover = ctx.getRoverManager().findRover(roverId);

            List<RoverCapability> caps = new ArrayList<>(payload.capabilities);

            if (rover == null) {
                // Rover novo → registar
                ctx.getRoverManager().registerRover(roverId, caps, sender);
                rover = ctx.getRoverManager().findRover(roverId);
                System.out.println(
                        "[Nave-Mãe] Novo rover " + roverId + " registado com " + caps.size() + " capacidades.");
            } else {
                // Rover já existente ->atualizar
                rover.addr = sender;
                rover.waiting = true;

                if (!caps.isEmpty()) {
                    rover.capabilities = new ArrayList<>(caps);
                }

                System.out.println("[Nave-Mãe] Rover " + roverId + " solicitou nova missão");
            }

            if (rover != null) {
                ctx.getMissionManager().assignMissionToRover(ctx.getProtocol(), rover);
            }
        }

    }

    /**
     * Handler para ACKs
     */
    public static class AckHandler implements MessageHandler<AckPayload> {

        @Override
        public void handle(MothershipContext ctx, Message<AckPayload> msg, InetSocketAddress sender) {
            AckPayload ack = msg.payload;

            System.out.println("[Nave-Mãe] ACK recebido do Rover " +
                    msg.roverId +
                    " (ref_type = " + ack.refType +
                    ", ref_id = " + ack.refId + ")");
        }
    }

    /**
     * Handler para progresso de missão
     */
    public static class ProgressHandler implements MessageHandler<MissionProgressPayload> {

        @Override
        public void handle(MothershipContext ctx, Message<MissionProgressPayload> msg, InetSocketAddress sender) {
            MissionProgressPayload progress = msg.payload;

            System.out.println("[Nave-Mãe] Rover " + msg.roverId +
                    " progresso missão " + msg.seq +
                    ": " + progress.progressPercent + "%");
        }
    }

    /**
     * Handler para conclusão de missão
     */
    public static class CompleteHandler implements MessageHandler<MissionCompletePayload> {

        @Override
        public void handle(MothershipContext ctx, Message<MissionCompletePayload> msg, InetSocketAddress sender) {

            MissionCompletePayload complete = msg.payload;

            System.out.println("[Nave-Mãe] Rover " + (msg.roverId) +
                    " completou missão " + msg.seq +
                    ": " + complete.summary);

            RoverInfo rover = ctx.getRoverManager().findRover(msg.roverId);
            if (rover != null) {
                rover.waiting = true;
            }
        }
    }
}