package com.stride.identity.platform.account;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.ChannelAccessStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A back-office user's permission to enter one platform channel (table name kept from the original schema). */
@Entity
@Table(name = "staff_channel_access")
@Getter
@Setter
public class UserChannelAccess extends StatusEntity<ChannelAccessStatus> {
    @Column(name = "user_account_id", nullable = false)
    private Long userAccountId;
    @Column(name = "channel", nullable = false)
    private String channel;
}
