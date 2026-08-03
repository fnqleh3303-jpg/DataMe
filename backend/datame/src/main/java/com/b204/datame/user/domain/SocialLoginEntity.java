package com.b204.datame.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "social_login",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_social_login_platform_platform_id",
                        columnNames = {"platform", "platform_id"}
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialLoginEntity {

    @Builder
    public SocialLoginEntity(UserEntity user, SocialLoginPlatform platform, String platformId) {
        this.user = user;
        this.platform = platform;
        this.platformId = platformId;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "social_login_id")
    private Long socialLoginId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    public void setUser(UserEntity user) {
        this.user = user;
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", length = 20, nullable = false)
    private SocialLoginPlatform platform;

    @Column(name = "platform_id", length = 100, nullable = false)
    private String platformId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
