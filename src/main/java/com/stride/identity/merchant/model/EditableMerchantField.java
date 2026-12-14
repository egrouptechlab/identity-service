package com.stride.identity.merchant.model;

import com.stride.identity.platform.organisation.Organisation;
import java.util.function.BiConsumer;
import java.util.function.Function;
import lombok.Value;

/**
 * A merchant field the profile edit route may change: how to read its current value, for the audit
 * row's old values, and how to apply a new one, which also validates it. The update service maps each
 * request field name to one of these; a name with no entry can't be edited there.
 */
@Value
public class EditableMerchantField {
    Function<Organisation, Object> currentValue;
    BiConsumer<Organisation, String> setter;
}
