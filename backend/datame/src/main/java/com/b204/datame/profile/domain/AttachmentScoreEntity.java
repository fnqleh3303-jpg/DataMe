package com.b204.datame.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "attachment_type",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_attachment_type_profile",
                columnNames = "profile_id"
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AttachmentScoreEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attachment_id")
    private Long attachmentId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false)
    private ProfileEntity profile;

    public void setProfile(ProfileEntity profile) {
        this.profile = profile;
    }

    @Column(name = "avoidant_attachment", nullable = false)
    private int avoidantAttachment;

    @Column(name = "anxious_attachment", nullable = false)
    private int anxiousAttachment;

    @Column(name = "secure_attachment", nullable = false)
    private int secureAttachment;

    @Builder
    public AttachmentScoreEntity(
            ProfileEntity profile,
            int avoidantAttachment,
            int anxiousAttachment,
            int secureAttachment
    ) {
        this.profile = profile;
        this.avoidantAttachment = avoidantAttachment;
        this.anxiousAttachment = anxiousAttachment;
        this.secureAttachment = secureAttachment;
    }
}
