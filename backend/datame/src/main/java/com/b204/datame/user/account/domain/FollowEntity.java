package com.b204.datame.user.account.domain;

import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "follow",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_follow_source_target",
                        columnNames = {"source_id", "target_id"}
                )
        },
        indexes = {
                @Index(name = "idx_follow_source_id", columnList = "source_id"),
                @Index(name = "idx_follow_target_id", columnList = "target_id")
        }
)
@Getter
@RequiredArgsConstructor
public class FollowEntity {

    @Builder
    public FollowEntity(UserEntity source, UserEntity target) {
        this.source = source;
        this.target = target;
    }
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "follow_id")
    private Long followId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id", nullable = false)
    private UserEntity source;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_id", nullable = false)
    private UserEntity target;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

}
