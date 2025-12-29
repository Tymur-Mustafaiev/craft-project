package ai.craft.notificationservice.grpc;

import ai.craft.notificationservice.proto.SmsRequest;
import ai.craft.notificationservice.proto.SmsResponse;
import ai.craft.notificationservice.proto.SmsServiceGrpc;
import ai.craft.notificationservice.service.TwilioSmsService;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;


@GrpcService
public class TwilioSmsGrpcService extends SmsServiceGrpc.SmsServiceImplBase {

    private final TwilioSmsService twilioSmsService;

    public TwilioSmsGrpcService(TwilioSmsService twilioSmsService) {
        this.twilioSmsService = twilioSmsService;
    }

    @Override
    public void sendSms(SmsRequest request, StreamObserver<SmsResponse> responseObserver) {
        try {
            String responseMessage = twilioSmsService.sendSms(request.getPhoneNumber(), request.getMessage());

            SmsResponse response = SmsResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage(responseMessage)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (Exception e) {
            SmsResponse response = SmsResponse.newBuilder()
                    .setSuccess(false)
                    .setMessage(e.getMessage())
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();
        }
    }
}
