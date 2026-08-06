package com.b204.datame.profile_update_log.domain;

import com.b204.datame.profile_update_log.repository.ProfileUpdateLogRepository;
import com.b204.datame.relation.domain.RelationEntity;
import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name="profile_update_log")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProfileUpdateLogEntity {
    @Builder
    public ProfileUpdateLogEntity(UserEntity user, RelationEntity relation, String log) {
        this.user = user;
        this.relation = relation;
        this.log = log;
    }
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "profile_update_log_id")
    private Long profileUpdateLogId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "relation_id", nullable = false)
    private RelationEntity relation;

    @Column(name = "log", nullable = false)
    private String log;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void setLog(String log) {
        this.log = log;
    }
}
