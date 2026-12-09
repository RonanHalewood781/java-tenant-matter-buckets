public final class LegalTechServiceTest {
  public static void main(String[] args) {
    LegalTechService service = new LegalTechService("test-key");
    String reminder = service.followUpDeadline("acme-law", "matter-104", "2026-11-15");
    if (!reminder.equals("Follow up matter-104 for acme-law on 2026-11-15")) {
      throw new AssertionError("deadline follow-up should retain the matter and tenant");
    }
    try {
      service.deliverSignedDocument("acme-law", "draft.pdf", false);
      throw new AssertionError("unsigned documents must not receive a download URL");
    } catch (IllegalArgumentException expected) {
      System.out.println("business decision passed");
    } catch (Exception unexpected) {
      throw new AssertionError(unexpected);
    }
  }
}
