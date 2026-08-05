package com.b204.datame.settings.domain;

import com.b204.datame.settings.dto.req.SettingsRequestDto;
import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "setting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SettingsEntity {
    @Builder
    public SettingsEntity(
            UserEntity user,
            boolean allAlertPermission,
            boolean analysisAlert,
            boolean chatAlert,
            boolean followAlert,
            boolean publicRequestAlert
    ) {
        this.user = user;
        this.allAlertPermission = allAlertPermission;
        this.analysisAlert = analysisAlert;
        this.chatAlert = chatAlert;
        this.followAlert = followAlert;
        this.publicRequestAlert = publicRequestAlert;
    }
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "setting_id")
    private Long settingId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserEntity user;

    public void setUser(UserEntity user) {
        this.user = user;
    }

    @Column(name = "all_alert_permission")
    private boolean allAlertPermission;

    @Column(name = "analysis_alert")
    private boolean analysisAlert;

    @Column(name = "chat_alert")
    private boolean chatAlert;

    @Column(name = "follow_alert")
    private boolean followAlert;

    @Column(name = "public_request_alert", nullable = false)
    private boolean publicRequestAlert;

    public void setBySettingRequestDto(SettingsRequestDto settingsRequestDto) {
        if(settingsRequestDto.getAllAlertPermission() != null)
            this.allAlertPermission = settingsRequestDto.getAllAlertPermission();
        if(settingsRequestDto.getAnalysisAlert() != null)
            this.analysisAlert = settingsRequestDto.getAnalysisAlert();
        if(settingsRequestDto.getChatAlert() != null)
            this.chatAlert = settingsRequestDto.getChatAlert();
        if(settingsRequestDto.getFollowAlert() != null)
            this.followAlert = settingsRequestDto.getFollowAlert();
        if(settingsRequestDto.getPublicRequestAlert() != null)
            this.publicRequestAlert = settingsRequestDto.getPublicRequestAlert();
    }
}
