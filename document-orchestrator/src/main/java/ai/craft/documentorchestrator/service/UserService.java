package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.entity.DocumentEntity;
import ai.craft.documentorchestrator.entity.UserEntity;
import ai.craft.documentorchestrator.repository.DocumentRepository;
import ai.craft.documentorchestrator.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;

    // Получение пользователя по ID
    public Mono<UserEntity> getUserByIdMono(Long userId) {
        return Mono.fromCallable(() ->
                        userRepository.findById(userId)
                                .orElseThrow(() -> new RuntimeException("User not found: " + userId))
                )
                .subscribeOn(Schedulers.boundedElastic());
    }

    // Получение документов пользователя
    public Flux<DocumentEntity> getDocumentsByUserMono(Long userId) {
        return Mono.fromCallable(() -> documentRepository.findAllByUserId(userId))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable);
    }
}
