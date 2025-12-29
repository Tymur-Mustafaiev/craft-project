package ai.craft.subscriptionservice.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_limits")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserLimitEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true, nullable = false)
    private UserEntity user;

    @Column(name = "structure_regeneration_limit", nullable = false)
    private Integer structureRegenerationLimit;

    @Column(name = "document_regeneration_limit", nullable = false)
    private Integer documentRegenerationLimit;

    @Column(name = "document_generation_limit", nullable = false)
    private Integer documentGenerationLimit;

    @Column(name = "reset_at", nullable = false)
    private LocalDateTime resetAt;
}
