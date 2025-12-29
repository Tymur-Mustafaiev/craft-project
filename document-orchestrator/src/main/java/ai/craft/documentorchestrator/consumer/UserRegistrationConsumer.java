package ai.craft.documentorchestrator.consumer;

import ai.craft.documentorchestrator.entity.UserEntity;
import ai.craft.documentorchestrator.repository.UserRepository;
import ai.craft.kafka.dto.UserRegistrationData;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserRegistrationConsumer {

    private static final Logger logger = LoggerFactory.getLogger(UserRegistrationConsumer.class);

    private final UserRepository userRepository;

    @Transactional
    @KafkaListener(topics = "user-registration", groupId = "document-orchestrator")
    public void handleUserRegistration(UserRegistrationData data) {
        logger.info("Received Kafka user registration event: {}", data);

        // если пользователь уже существует — просто игнорируем
        if (userRepository.existsById(data.getUserId())) {
            logger.info("User already exists: {}", data.getUserId());
            return;
        }

        UserEntity user = UserEntity.builder()
                .id(data.getUserId())
                .firstName(data.getFirstName())
                .lastName(data.getLastName())
                .build();

        userRepository.save(user);
        logger.info("User saved into local DB: {}", data.getUserId());
    }
}
