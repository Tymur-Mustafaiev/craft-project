package ai.craft.documentorchestrator.config;

import ai.craft.kafka.dto.UserRegistrationData;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;

@Configuration
@EnableKafka
public class KafkaConsumerConfig {

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, UserRegistrationData> kafkaListenerContainerFactory(
            ConsumerFactory<String, UserRegistrationData> consumerFactory
    ) {
        ConcurrentKafkaListenerContainerFactory<String, UserRegistrationData> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        return factory;
    }
}
