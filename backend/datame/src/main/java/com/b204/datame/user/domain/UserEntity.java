package com.b204.datame.user.domain;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.notification.domain.NotificationEntity;
import com.b204.datame.persona.domain.PersonaChat;
import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.share.domain.ProfileShareSettingEntity;
import com.b204.datame.profile_update_log.domain.ProfileUpdateLogEntity;
import com.b204.datame.public_chat.domain.PublicChatEntity;
import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.settings.domain.SettingsEntity;
import com.b204.datame.user.account.domain.FollowEntity;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
    @Column(name="name", length=40, nullable = false)
    private String name;
    
    // 닉네임 unique
    @Column(name="nickname", length=40, unique = true, nullable = false)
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

    @Column(name="aes_key", nullable = false, length=512)
    private byte[] wrappedAesKey;

    @Enumerated(EnumType.STRING)
    @Column(name="role", length=20, nullable = false)
    private UserRoleType role;

    // CASCADE를 위한 Field
    @OneToMany(
            mappedBy = "user",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<ProfileEntity> profiles = new ArrayList<>();

    @OneToMany(
            mappedBy = "user",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<SocialLoginEntity> socialLogins = new ArrayList<>();

    @OneToMany(
            mappedBy = "user",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<AnalysisJobEntity> analysisJobs = new ArrayList<>();

    @OneToMany(
            mappedBy = "user",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<NotificationEntity> notifications = new ArrayList<>();

    @OneToMany(
            mappedBy = "source",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<FollowEntity> following = new ArrayList<>();

    @OneToMany(
            mappedBy = "target",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<FollowEntity> followers = new ArrayList<>();

    @OneToMany(
            mappedBy = "user",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<ProfileShareSettingEntity> profileShareSettings = new ArrayList<>();

    @OneToMany(
            mappedBy = "user",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<ProfileUpdateLogEntity> profileUpdateLogs = new ArrayList<>();

    @OneToMany(
            mappedBy = "requester",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<PublicRequestEntity> sentPublicRequests = new ArrayList<>();

    @OneToMany(
            mappedBy = "approver",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<PublicRequestEntity> receivedPublicRequests = new ArrayList<>();

    @OneToMany(
            mappedBy = "personaOwner",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<PublicChatEntity> publicChats = new ArrayList<>();

    @OneToMany(
            mappedBy = "owner",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<PersonaChat> ownedPersonaChats = new ArrayList<>();

    @OneToOne(
            mappedBy = "user",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private SettingsEntity settings;

    public void addProfile(ProfileEntity profile) {
        profiles.add(profile);
        profile.setUser(this);
    }

    public void addSocialLogin(SocialLoginEntity socialLogin) {
        socialLogins.add(socialLogin);
        socialLogin.setUser(this);
    }

    public void addAnalysisJob(AnalysisJobEntity analysisJob) {
        analysisJobs.add(analysisJob);
        analysisJob.setUser(this);
    }

    public void addNotification(NotificationEntity notification) {
        notifications.add(notification);
        notification.setUser(this);
    }

    public void setSettings(SettingsEntity settings) {
        this.settings = settings;
        settings.setUser(this);
    }

    public void setPassword(String encodedPassword) {
        this.password = encodedPassword;
    }
    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public void setUserImageEntity(UserImageEntity userImageEntity) {
        this.userImageEntity = userImageEntity;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
