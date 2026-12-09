import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LegalTechService {
  // The copied call idiom is storage.object.presign.
  private static final String BASE_URL = "https://api.infrai.cc";
  private final String key;
  private final HttpClient http;

  public LegalTechService(String key) {
    this.key = key;
    this.http = HttpClient.newHttpClient();
  }

  public String provisionTenant(String tenantId) throws IOException, InterruptedException {
    String bucket = "matter-" + tenantId;
    call("POST", "/v1/storage/bucket/create", "{\"name\":\"" + bucket + "\"}");
    try {
      String response = call("POST", "/v1/account/keys/create",
          "{\"name\":\"tenant-" + tenantId + "\",\"scopes\":[\"storage.object.presign\"],\"idempotency_key\":\"tenant-" + tenantId + "-credential\"}");
      Matcher matcher = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").matcher(response);
      if (!matcher.find()) {
        throw new IOException("Infrai key creation response did not contain a credential id");
      }
      return matcher.group(1);
    } catch (IOException | InterruptedException failure) {
      try {
        call("DELETE", "/v1/storage/bucket/delete/" + bucket, null);
      } catch (IOException | InterruptedException cleanupFailure) {
        failure.addSuppressed(cleanupFailure);
      }
      throw failure;
    }
  }

  public String deliverSignedDocument(String tenantId, String documentKey, boolean signed)
      throws IOException, InterruptedException {
    if (!signed) {
      throw new IllegalArgumentException("signed documents only");
    }
    String bucket = "matter-" + tenantId;
    return call("POST", "/v1/storage/object/presign/" + bucket + "/" + documentKey,
        "{\"op\":\"get\",\"expires_seconds\":900,\"idempotency_key\":\"download-" + tenantId + "-" + documentKey + "\"}");
  }

  public String followUpDeadline(String tenantId, String matterId, String dueDate) {
    return "Follow up " + matterId + " for " + tenantId + " on " + dueDate;
  }

  public void offboardTenant(String tenantId, String credentialId) throws IOException, InterruptedException {
    call("DELETE", "/v1/account/keys/revoke/" + credentialId, null);
    call("DELETE", "/v1/storage/bucket/delete/matter-" + tenantId, null);
  }

  private String call(String method, String path, String body) throws IOException, InterruptedException {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(BASE_URL + path))
        .header("Authorization", "Bearer " + key)
        .header("Content-Type", "application/json")
        .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
    HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    String envelope = response.body();
    if (!envelope.contains("\"ok\":true")) {
      throw new IOException("Infrai request rejected: " + errorText(envelope));
    }
    return envelope;
  }

  private static String errorText(String envelope) {
    Matcher matcher = Pattern.compile("\\\"message\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").matcher(envelope);
    return matcher.find() ? matcher.group(1) : "request returned an unsuccessful envelope";
  }

  public static void main(String[] args) throws Exception {
    String apiKey = System.getenv("INFRAI_API_KEY");
    if (apiKey == null || apiKey.isBlank()) {
      throw new IllegalStateException("Set INFRAI_API_KEY before running the example");
    }
    LegalTechService service = new LegalTechService(apiKey);
    String credentialId = null;
    try {
      credentialId = service.provisionTenant("acme-law");
      System.out.println(service.deliverSignedDocument("acme-law", "signed/engagement-letter.pdf", true));
      System.out.println(service.followUpDeadline("acme-law", "matter-104", "2026-11-15"));
    } finally {
      if (credentialId != null) {
        service.offboardTenant("acme-law", credentialId);
      }
    }
  }
}
