package ai.craft.notificationservice.grpc;

import ai.craft.notificationservice.enums.SenderType;
import ai.craft.notificationservice.proto.NotificationRequest;
import ai.craft.notificationservice.proto.NotificationResponse;
import ai.craft.notificationservice.proto.NotificationServiceGrpc;
import ai.craft.notificationservice.service.EmailService;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.springframework.beans.factory.annotation.Autowired;

@GrpcService
public class NotificationGrpcService extends NotificationServiceGrpc.NotificationServiceImplBase {

    private final EmailService emailService;

    @Autowired
    public NotificationGrpcService(EmailService emailService) {
        this.emailService = emailService;
    }

    @Override
    public void sendNewListingsNotification(NotificationRequest request, StreamObserver<NotificationResponse> responseObserver) {
        try {
            emailService.sendEmail(SenderType.SENDER_NOTIFICATION, request.getEmail(), request.getSubject(), request.getBody());

            NotificationResponse response = NotificationResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage("Notification email sent successfully")
                    .build();
            responseObserver.onNext(response);
        } catch (Exception e) {
            NotificationResponse response = NotificationResponse.newBuilder()
                    .setSuccess(false)
                    .setMessage("Failed to send notification email: " + e.getMessage())
                    .build();
            responseObserver.onNext(response);
        } finally {
            responseObserver.onCompleted();
        }
    }
}