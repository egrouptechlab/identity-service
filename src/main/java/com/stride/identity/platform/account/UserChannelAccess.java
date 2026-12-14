package com.stride.identity.platform.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A back-office user's permission to enter one platform channel (table name kept from the original schema). */
@Entity
@Table(name = "staff_channel_access")
@Getter
@Setter
public class UserChannelAccess {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "user_account_id", nullable = false) private Long userAccountId;
    @Column(name = "channel", nullable = false) private String channel;
    @Column(name = "status", nullable = false) private String status;
    @Column(name = "status_description") private String statusDescription;
}
