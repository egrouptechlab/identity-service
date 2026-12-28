package com.stride.identity.merchant.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.platform.security.AccessSession;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

class MerchantControllerTest {

    @Test
    void resyncRequiresMerchantSync() throws NoSuchMethodException {
        Method resync = MerchantController.class.getDeclaredMethod("resync", long.class, AccessSession.class);

        assertThat(resync.getAnnotation(PreAuthorize.class).value()).isEqualTo(Permissions.CAN_SYNC_MERCHANT);
        assertThat(Permissions.CAN_SYNC_MERCHANT).isEqualTo("hasAuthority('backoffice.merchant.sync')");
    }
}
