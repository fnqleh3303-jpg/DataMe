package com.b204.datame.profile.domain;

import com.b204.datame.relation.domain.RelationEntity;
import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "profile",
        indexes = @Index(
                name = "idx_profile_current_lookup",
                columnList = "user_id, relation_id, created_at, profile_id"
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProfileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "profile_id")
    private Long profileId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "relation_id", nullable = false)
    private RelationEntity relation;

    @Column(name = "conversation_type", length = 30, nullable = false)
    private String conversationType;

    @Column(name = "conversation_type_intro", length = 100, nullable = false)
    private String conversationTypeIntro;

    @Column(name = "stable_relationship", nullable = false)
    private int stableRelationship;

    @Column(name = "preference_energy", nullable = false)
    private int preferenceEnergy;

    @Column(name = "reaction", nullable = false)
    private int reaction;

    @Column(name = "reply_speed", nullable = false)
    private int replySpeed;

    @Column(name = "participation_rate", nullable = false)
    private int participationRate;

    @Column(name = "expression", nullable = false)
    private int expression;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "public", nullable = false)
    private boolean isPublic;

    @OneToOne(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    private AttachmentScoreEntity attachmentScore;

    @OneToOne(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    private WordAnalysisEntity wordAnalysis;

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<WordCountEntity> wordCounts = new ArrayList<>();

    @Builder
    public ProfileEntity(
            UserEntity user,
            RelationEntity relation,
            String conversationType,
            String conversationTypeIntro,
            int stableRelationship,
            int preferenceEnergy,
            int reaction,
            int replySpeed,
            int participationRate,
            int expression,
            boolean isPublic
    ) {
        this.user = user;
        this.relation = relation;
        this.conversationType = conversationType;
        this.conversationTypeIntro = conversationTypeIntro;
        this.stableRelationship = stableRelationship;
        this.preferenceEnergy = preferenceEnergy;
        this.reaction = reaction;
        this.replySpeed = replySpeed;
        this.participationRate = participationRate;
        this.expression = expression;
        this.isPublic = isPublic;
    }

    public void setAttachmentScore(AttachmentScoreEntity attachmentScore) {
        this.attachmentScore = attachmentScore;
        attachmentScore.setProfile(this);
    }

    public void setWordAnalysis(WordAnalysisEntity wordAnalysis) {
        this.wordAnalysis = wordAnalysis;
        wordAnalysis.setProfile(this);
    }

    public void addWordCount(WordCountEntity wordCount) {
        wordCounts.add(wordCount);
        wordCount.setProfile(this);
    }

    public void setUser(UserEntity user) {
        this.user = user;
    }
}
