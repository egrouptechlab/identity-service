# Shared customer registration

The shared identity account is the first step for customers of any product. Product enrollment and
KYC are separate decisions made by the product the customer is accessing. Registration grants no
product permissions.

## API

`POST /api/v1/identity/customers/register` accepts:

| Field | Required | Value |
| --- | --- | --- |
| `firstName`, `lastName` | yes | up to 100 characters |
| `email` | yes | also the sign-in username |
| `phoneNumber` | yes | digits with the country code, e.g. `254712345678` |
| `gender` | yes | `MALE`, `FEMALE` or `OTHER` |
| `countryCode` | yes | the country that issued the ID: two letters, from the supported countries |
| `idType` | yes | `NATIONAL_ID`, `PASSPORT` or `ALIEN_ID` |
| `idNumber` | yes | up to 30 characters; stored without spaces, in upper case |
| `password` | yes | 12–128 characters |

A successful response is `201` with `accountId` and `status: PENDING` in the standard API envelope.
An email, phone number or ID document already held by a person is rejected with 422 on this public
route; registration never attaches an unverified caller to an existing person. The ID details are
stored as given and are not checked with the issuer.

An existing merchant or ops user signs in first, then calls
`POST /api/v1/identity/customers/enroll` with their access token. This attaches the shared customer
profile to that same account; it does not create another username or grant access to a product.

`POST /api/v1/identity/customers/verify` accepts `token` and returns `204`. The token expires after
24 hours and can be used once. Only verification changes the customer account to `ACTIVE`, after
which `/api/v1/identity/auth/login` can issue a session. The token is stored as a SHA-256 hash in
`customer_email_verification`; the email message is stored in the transactional outbox.
If the code is lost or expires, `POST /api/v1/identity/customers/resend-verification` accepts
`email` and returns `204` for every account state. A pending account receives a replacement code,
at most once every five minutes. The previous code becomes invalid.

A new merchant user (ONB-09, `POST /api/v1/merchants/{merchantId}/users`) is `ACTIVE` immediately:
identity generates its password, bcrypt-hashes it for storage, and sends the plaintext once
through the same outbox — by SMS if the person has a phone number on file, otherwise by email.
`passwordChangeRequired` starts `true`, so the user can sign in with it right away but gains no
role permissions until `POST /api/v1/identity/auth/change-password` sets their own. A merchant
administrator can call
`POST /api/v1/merchants/{merchantId}/users/{linkId}/resend-credentials` for an active user to
generate and deliver a fresh password the same way; the previous password stops working at once.

## Communication contract

Identity publishes to the stage's `<stage>.communication` exchange with routing key
`communication.requested`. The message body follows Collection's envelope:

```json
{
  "eventId": "stable UUID per outbox row",
  "event": "communication.requested",
  "payload": {
    "data": {
      "senderName": "Stride Pay",
      "referenceNumber": "customer-registration:42:unique-request-id",
      "envelope": [{"mobileNumber": null, "email": "customer@example.com", "message": "...", "notificationType": "Email"}]
    }
  }
}
```

`event_type` and `event_id` headers carry the same event name and UUID. Communication Service
should deduplicate by `eventId` or `referenceNumber`. Identity requires a positive broker confirm
and a routed message before marking the outbox row published. A timed sweep retries failed rows.
After ten failed attempts the row remains unpublished and an `IdentityOutbox` error identifies it
for repair and manual retry.

Apply `database/identity_mssql_patch.sql` before deployment. Supply `COMMUNICATION_EXCHANGE`,
`RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_VHOST`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`
in the stack. Dev and prod use TLS, matching Collection's broker settings.
The consumer owns the queue binding. Keep outbox access limited because verification codes and
merchant users' generated passwords are present in pending message bodies.
