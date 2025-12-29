package ai.craft.subscriptionservice.controller;

import ai.craft.subscriptionservice.dto.UserLimitDocumentGenDto;
import ai.craft.subscriptionservice.dto.UserLimitDocumentRegenDto;
import ai.craft.subscriptionservice.dto.UserLimitStructureRegenDto;
import ai.craft.subscriptionservice.service.UserLimitService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/limits")
@RequiredArgsConstructor
public class UserLimitController {

    private final UserLimitService userLimitService;

    /** Получение лимита генерации структуры для пользователя */
    @GetMapping("/{userId}/structure-regeneration")
    public ResponseEntity<UserLimitStructureRegenDto> getStructureRegenerationLimit(@PathVariable Long userId) {
        UserLimitStructureRegenDto dto = userLimitService.getStructureRegenerationLimit(userId);
        return ResponseEntity.ok(dto);
    }

    /** Получение лимита перегенерации документа для пользователя */
    @GetMapping("/{userId}/document-regeneration")
    public ResponseEntity<UserLimitDocumentRegenDto> getDocumentRegenerationLimit(@PathVariable Long userId) {
        UserLimitDocumentRegenDto dto = userLimitService.getDocumentRegenerationLimit(userId);
        return ResponseEntity.ok(dto);
    }

    /** Получение лимита создания нового документа для пользователя */
    @GetMapping("/{userId}/document-generation")
    public ResponseEntity<UserLimitDocumentGenDto> getDocumentGenerationLimit(@PathVariable Long userId) {
        UserLimitDocumentGenDto dto = userLimitService.getDocumentGenerationLimit(userId);
        return ResponseEntity.ok(dto);
    }

    /** Потребление лимита генерации структуры (например, при создании структуры) */
    @PostMapping("/{userId}/consume-structure-regeneration")
    public ResponseEntity<Void> consumeStructureRegeneration(@PathVariable Long userId) {
        userLimitService.consumeStructureRegeneration(userId);
        return ResponseEntity.ok().build();
    }

    /** Потребление лимита перегенерации документа */
    @PostMapping("/{userId}/consume-document-regeneration")
    public ResponseEntity<Void> consumeDocumentRegeneration(@PathVariable Long userId) {
        userLimitService.consumeDocumentRegeneration(userId);
        return ResponseEntity.ok().build();
    }

    /** Потребление лимита создания нового документа */
    @PostMapping("/{userId}/consume-document-generation")
    public ResponseEntity<Void> consumeDocumentGeneration(@PathVariable Long userId) {
        userLimitService.consumeDocumentGeneration(userId);
        return ResponseEntity.ok().build();
    }
}
