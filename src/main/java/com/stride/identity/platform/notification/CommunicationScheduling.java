package com.stride.identity.platform.notification;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables asynchronous post-commit publishing and scheduled recovery of pending communication rows. */
@Configuration
@EnableAsync
@EnableScheduling
public class CommunicationScheduling {}
