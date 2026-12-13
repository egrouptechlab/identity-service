package com.stride.identity.platform.account;

import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Display names of user accounts, for "created by" and audit actor columns. Two queries per call,
 * whatever the number of accounts. A name is kept for history even if its person was later removed.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountDirectory {

    private final UserAccountRepository accounts;
    private final PersonRepository people;

    /** User account id -> "First Last"; ids with no account or person are absent. */
    public Map<Long, String> fullNames(final Collection<Long> userAccountIds) {
        List<Long> ids = userAccountIds.stream().filter(Objects::nonNull).distinct().toList();
        Map<Long, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        List<UserAccount> found = accounts.findAllById(ids);
        Map<Long, Person> persons = people.findAllById(found.stream().map(UserAccount::getPersonId)
                        .filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(Person::getId, Function.identity()));
        found.forEach(account -> {
            Person person = persons.get(account.getPersonId());
            if (person != null) {
                names.put(account.getId(), fullName(person));
            }
        });
        return names;
    }

    public static String fullName(final Person person) {
        return person.getFirstName() + " " + person.getLastName();
    }
}
