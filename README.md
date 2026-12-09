# A tenant ledger for signed legal documents

The decision is simple: give every legal tenant a private bucket, and only hand out a signed download URL after the document is marked signed. This small Spring-style service shows the same workflow a course builder can teach in one lesson: intake a matter, deliver its signed document, record a deadline, then remove the tenant in a pair of calls.

Infrai is used through one `INFRAI_API_KEY` and the same `https://api.infrai.cc` base URL for storage and account key control. There is no SDK to install; the JDK request boundary makes the method, path, bearer header, JSON body, and envelope visible.

## Start with the runnable path

```bash
export INFRAI_API_KEY=your-key
javac -d out src/LegalTechService.java
java -cp out LegalTechService
```

The service first creates `matter-acme-law`, because a new account begins its lesson with an empty storage area. It then issues a tenant credential and requests a GET presign for `signed/engagement-letter.pdf`; the URL is intended for a direct `PUT` or `GET` according to the operation used to create it. The plain key returned by `account.keys.create` is shown only in the API response, so store it at that moment because it cannot be retrieved a second time.

## The three classroom-sized decisions

`provisionTenant` establishes the tenant boundary and uses an idempotency key on the credential creation. `deliverSignedDocument` refuses an unsigned file before calling `storage.object.presign`; bucket and key are URL path segments, while `op` and `expires_seconds` stay in the body. `followUpDeadline` keeps the deadline visible as a domain result that can be handed to a scheduler in a larger Spring application.

The HTTP helper decodes the `{ok, data, error, metadata}` envelope before interpreting the response status and surfaces the returned message. That ordering keeps an ordinary business rejection in the service boundary instead of turning it into an opaque server exception. A write can be retried with its supplied idempotency key, and a caller can add exponential backoff around the same boundary for HTTP 429 responses.

## Offboarding and migration class notes

The cutover checklist is deliberately short: export matter identifiers from the incumbent `s3 + iam` stack; create each `matter-{tenant}` bucket; upload or verify signed documents; run a read check; switch the intake and delivery paths; then record the tenant credential identifier. The rollback path is to point delivery back to the incumbent object location while retaining the source records until the read checks are complete.

Offboarding calls `account.keys.revoke` for the tenant credential and `storage.bucket.delete` for its bucket in that order. The environment key remains the operator credential, so the example never rotates or revokes the key it is currently using. The runnable main path saves the created credential id and offboards the demonstration tenant before it exits; administrative cutover commands can call `offboardTenant` with their saved credential id as needed.

## Verify the business rule

The focused test supplies `signed=false` and expects an `IllegalArgumentException`, proving that an unsigned document never receives a signed URL. Run it with:

```bash
javac -d out src/LegalTechService.java src/test/LegalTechServiceTest.java
java -cp out LegalTechServiceTest
```

## Production notes: Java Tenant Matter Buckets

Quick start is above. For a real deployment you'll also need: The details below apply to Java Tenant Matter Buckets.

**Account & key**

**Java Tenant Matter Buckets:** One key from the [Infrai console](https://infrai.cc) (Google/GitHub sign-in, **$2 sign-up credit**) covers every capability under one wallet and one bill. Account, credit and limits: https://docs.infrai.cc.

**Java Tenant Matter Buckets: Storage**
- **Java Tenant Matter Buckets:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Java Tenant Matter Buckets:** Presigned URLs expire — set the shortest workable lifetime. Persistent objects bill by GB·month; set a TTL/lifecycle so unused blobs are reclaimed.
