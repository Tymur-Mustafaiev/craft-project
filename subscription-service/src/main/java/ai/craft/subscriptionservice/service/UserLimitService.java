package ai.craft.subscriptionservice.service;

import ai.craft.subscriptionservice.dto.UserLimitDocumentGenDto;
import ai.craft.subscriptionservice.dto.UserLimitDocumentRegenDto;
import ai.craft.subscriptionservice.dto.UserLimitStructureRegenDto;
import ai.craft.subscriptionservice.entity.UserEntity;
import ai.craft.subscriptionservice.entity.UserLimitEntity;
import ai.craft.subscriptionservice.repository.UserLimitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserLimitService {

    private final UserLimitRepository userLimitRepository;

    private static final int DEFAULT_STRUCTURE_REGEN_LIMIT = 3;
    private static final int DEFAULT_DOCUMENT_REGEN_LIMIT = 3;
    private static final int DEFAULT_DOCUMENT_GEN_LIMIT = 5;
    private static final int RESET_PERIOD_DAYS = 30;


    @Transactional(readOnly = true)
    public UserLimitStructureRegenDto getStructureRegenerationLimit(Long userId) {
        UserLimitEntity limit = getAndResetIfExpired(userId);
        return new UserLimitStructureRegenDto(userId, limit.getStructureRegenerationLimit());
    }

    @Transactional(readOnly = true)
    public UserLimitDocumentRegenDto getDocumentRegenerationLimit(Long userId) {
        UserLimitEntity limit = getAndResetIfExpired(userId);
        return new UserLimitDocumentRegenDto(userId, limit.getDocumentRegenerationLimit());
    }

    @Transactional(readOnly = true)
    public UserLimitDocumentGenDto getDocumentGenerationLimit(Long userId) {
        UserLimitEntity limit = getAndResetIfExpired(userId);
        return new UserLimitDocumentGenDto(userId, limit.getDocumentGenerationLimit());
    }


    /** Создание лимитов при регистрации нового пользователя */
    public void createLimitsForNewUser(UserEntity user) {
        if (userLimitRepository.findByUserId(user.getId()).isPresent()) return;

        UserLimitEntity limits = UserLimitEntity.builder()
                .user(user)
                .structureRegenerationLimit(DEFAULT_STRUCTURE_REGEN_LIMIT)
                .documentRegenerationLimit(DEFAULT_DOCUMENT_REGEN_LIMIT)
                .documentGenerationLimit(DEFAULT_DOCUMENT_GEN_LIMIT)
                .resetAt(LocalDateTime.now().plusDays(RESET_PERIOD_DAYS))
                .build();

        userLimitRepository.save(limits);
    }

    /** Понижение лимита при генерации структуры */
    @Transactional
    public void consumeStructureRegeneration(Long userId) {
        UserLimitEntity limit = getAndResetIfExpired(userId);

        if (limit.getStructureRegenerationLimit() <= 0) {
            throw new IllegalStateException("Structure regeneration limit exceeded");
        }

        limit.setStructureRegenerationLimit(limit.getStructureRegenerationLimit() - 1);
    }

    /** Понижение лимита при перегенерации документа */
    @Transactional
    public void consumeDocumentRegeneration(Long userId) {
        UserLimitEntity limit = getAndResetIfExpired(userId);

        if (limit.getDocumentRegenerationLimit() <= 0) {
            throw new IllegalStateException("Document regeneration limit exceeded");
        }

        limit.setDocumentRegenerationLimit(limit.getDocumentRegenerationLimit() - 1);
    }

    /** Понижение лимита при создании нового документа */
    @Transactional
    public void consumeDocumentGeneration(Long userId) {
        UserLimitEntity limit = getAndResetIfExpired(userId);

        if (limit.getDocumentGenerationLimit() <= 0) {
            throw new IllegalStateException("Document generation limit exceeded");
        }

        limit.setDocumentGenerationLimit(limit.getDocumentGenerationLimit() - 1);
    }

    /** Получение лимита с проверкой на истечение срока и автоматическим сбросом */
    @Transactional
    public UserLimitEntity getAndResetIfExpired(Long userId) {
        UserLimitEntity limit = userLimitRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Limits for user not found"));

        if (limit.getResetAt().isBefore(LocalDateTime.now())) {
            limit.setStructureRegenerationLimit(DEFAULT_STRUCTURE_REGEN_LIMIT);
            limit.setDocumentRegenerationLimit(DEFAULT_DOCUMENT_REGEN_LIMIT);
            limit.setDocumentGenerationLimit(DEFAULT_DOCUMENT_GEN_LIMIT);
            limit.setResetAt(LocalDateTime.now().plusDays(RESET_PERIOD_DAYS));
        }

        return limit;
    }

    /** Ежедневная проверка и сброс всех истёкших лимитов */
    @Transactional
    public void resetExpiredLimits() {
        LocalDateTime now = LocalDateTime.now();
        userLimitRepository.findAll().stream()
                .filter(limit -> limit.getResetAt().isBefore(now))
                .forEach(limit -> {
                    limit.setStructureRegenerationLimit(DEFAULT_STRUCTURE_REGEN_LIMIT);
                    limit.setDocumentRegenerationLimit(DEFAULT_DOCUMENT_REGEN_LIMIT);
                    limit.setDocumentGenerationLimit(DEFAULT_DOCUMENT_GEN_LIMIT);
                    limit.setResetAt(now.plusDays(RESET_PERIOD_DAYS));
                });
        userLimitRepository.saveAll(userLimitRepository.findAll());
    }
}
