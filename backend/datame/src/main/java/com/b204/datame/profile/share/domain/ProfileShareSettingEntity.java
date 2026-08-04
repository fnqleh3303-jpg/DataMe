package com.b204.datame.profile.share.domain;

import com.b204.datame.relation.domain.RelationEntity;
import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 사용자와 관계별 프로필 공개 설정을 보관한다.
 *
 * <p>분석 결과인 {@code ProfileEntity}는 새 분석마다 행이 추가되므로,
 * 사용자가 선택한 공개 설정은 별도 생명주기를 갖는 이 엔티티에 저장한다.</p>
 */
@Entity
@Table(
        name = "profile_share_setting",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_profile_share_setting_user_relation",
                columnNames = {"user_id", "relation_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProfileShareSettingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "profile_share_setting_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "relation_id", nullable = false)
    private RelationEntity relation;

    @Column(name = "is_public", nullable = false)
    private boolean isPublic;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    private ProfileShareSettingEntity(
            UserEntity user,
            RelationEntity relation,
            boolean isPublic
    ) {
        this.user = user;
        this.relation = relation;
        this.isPublic = isPublic;
    }

    /** 새 설정 행을 생성할 때 연관관계와 공개 상태를 한 번에 지정한다. */
    public static ProfileShareSettingEntity create(
            UserEntity user,
            RelationEntity relation,
            boolean isPublic
    ) {
        return new ProfileShareSettingEntity(user, relation, isPublic);
    }

    /** 기존 행의 공개 상태만 변경하고 사용자·관계 식별자는 유지한다. */
    public void updatePublic(boolean isPublic) {
        this.isPublic = isPublic;
    }
}
