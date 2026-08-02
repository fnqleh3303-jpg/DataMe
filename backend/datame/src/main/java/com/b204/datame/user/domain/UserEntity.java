package com.b204.datame.user.domain;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "user")
@Getter
@RequiredArgsConstructor
public class UserEntity {
    @Builder
    public UserEntity(String name, String nickname, String email, String password, UserImageEntity userImageEntity, UserLoginType loginType, byte[] wrappedAesKey, UserRoleType role) {
        this.name = name;
        this.nickname = nickname;
        this.email = email;
        this.password = password;
        this.userImageEntity = userImageEntity;
        this.loginType = loginType;
        this.wrappedAesKey = wrappedAesKey;
        this.role = role;
    }


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    // 이름
    @Column(name="name", length=40)
    private String name;
    
    // 닉네임 미설정 가능
    @Column(name="nickname", length=40, unique = true)
    private String nickname;

    // social login으로 인한 email nullable
    @Column(name = "email", length = 100, unique = true)
    private String email;

    // social login으로 인한 password nullable
    @Column(name = "password", length = 100, nullable = true)
    private String password;

    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "user_image_id")
    private UserImageEntity userImageEntity;

    @Enumerated(EnumType.STRING)
    @Column(name="login_type", length=20, nullable = false)
    private UserLoginType loginType;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", updatable = true)
    private LocalDateTime updatedAt;

    @Column(name="deleted_at")
    private LocalDateTime deletedAt;

    @Column(name="aes_key", nullable = false, length=512)
    private byte[] wrappedAesKey;

    @Enumerated(EnumType.STRING)
    @Column(name="role", length=20, nullable = false)
    private UserRoleType role;

    public void setPassword(String encodedPassword) {
        this.password = encodedPassword;
    }
    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public void setUserImageEntity(UserImageEntity userImageEntity) {
        this.userImageEntity = userImageEntity;
    }
}
