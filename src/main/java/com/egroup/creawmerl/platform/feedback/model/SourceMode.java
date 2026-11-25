package com.egroup.creawmerl.platform.feedback.model;

/** How WhatsApp feedback was given, stored by name in {@code feedback.source_mode}; empty for USSD. */
public enum SourceMode {
    /** One question per message, through chat menus. */
    CHAT,
    /** A WhatsApp Flows form sent as one answer. */
    FLOW
}
