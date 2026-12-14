package com.stride.identity.merchant.model;

import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.platform.person.Person;
import lombok.Value;

/** The three rows behind one merchant user: its link to the merchant, its sign-in account and the person. */
@Value
public class MerchantUserRecord {
    OrganisationUser link;
    UserAccount account;
    Person person;
}
