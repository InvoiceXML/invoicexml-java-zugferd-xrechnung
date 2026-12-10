package com.invoicexml.zugferdxrechnung;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.invoicexml.zugferdxrechnung.email.EmailMessage;
import com.invoicexml.zugferdxrechnung.model.InvoiceDocument;
import com.invoicexml.zugferdxrechnung.model.InvoiceNote;
import com.invoicexml.zugferdxrechnung.model.InvoiceOptions;
import com.invoicexml.zugferdxrechnung.model.PaymentAccount;
import com.invoicexml.zugferdxrechnung.model.PaymentDetails;
import com.invoicexml.zugferdxrechnung.model.SellerIdentifier;
import com.invoicexml.zugferdxrechnung.model.UblProfile;
import com.invoicexml.zugferdxrechnung.model.XRechnungSyntax;
import java.time.Duration;
import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ModelTest {

    private final ObjectMapper mapper = Json.newMapper();

    @Test
    void invoiceRoundTripsThroughJson() throws Exception {
        InvoiceDocument original = Fixtures.invoice()
                .addNote("Plain note")
                .addNote(InvoiceNote.of("Skonto", "AAB"));

        InvoiceDocument copy = mapper.readValue(mapper.writeValueAsBytes(original), InvoiceDocument.class);

        assertEquals(original, copy);
        assertEquals(original.hashCode(), copy.hashCode());
    }

    @Test
    void notesAreSentAsObjects() throws Exception {
        String json = mapper.writeValueAsString(new InvoiceDocument().addNote("Hallo"));
        assertEquals("{\"notes\":[{\"note\":\"Hallo\"}]}", json);
    }

    @Test
    void identifierFactories() {
        assertEquals("0088", SellerIdentifier.of("4000001123452", "0088").getSchemeId());
        assertEquals(null, SellerIdentifier.of("HRB 12345").getSchemeId());
    }

    @Test
    void syntaxParsesCaseInsensitively() {
        assertEquals(XRechnungSyntax.CII, XRechnungSyntax.fromValue("CII"));
        assertThrows(IllegalArgumentException.class, () -> XRechnungSyntax.fromValue("pdf"));
    }

    @Test
    void ublProfileRoundTrips() throws Exception {
        String json = mapper.writeValueAsString(new InvoiceOptions().setProfile(UblProfile.PEPPOL_BIS_3));
        assertEquals("{\"profile\":\"peppol-bis-3\"}", json);
        assertEquals(UblProfile.PEPPOL_BIS_3, mapper.readValue(json, InvoiceOptions.class).getProfile());
        assertEquals(List.of("en16931", "peppol-bis-3", "nlcius", "ehf", "xrechnung", "pint"),
                Arrays.stream(UblProfile.values()).map(UblProfile::getValue).collect(Collectors.toList()));
        assertEquals(UblProfile.XRECHNUNG, UblProfile.fromValue("XRechnung"));
        assertThrows(IllegalArgumentException.class, () -> UblProfile.fromValue("pint-sg"));
    }

    @Test
    void paymentAccountsAreSentAsAList() throws Exception {
        PaymentDetails details = new PaymentDetails()
                .addPaymentAccount(new PaymentAccount().setPaymentAccountIdentifier("DE89370400440532013000").setBic("COBADEFFXXX"))
                .addPaymentAccount(new PaymentAccount().setPaymentAccountIdentifier("DE02120300000000202051"));

        assertEquals("{\"paymentAccounts\":[{\"paymentAccountIdentifier\":\"DE89370400440532013000\",\"bic\":\"COBADEFFXXX\"},"
                + "{\"paymentAccountIdentifier\":\"DE02120300000000202051\"}]}", mapper.writeValueAsString(details));
    }

    @Test
    @SuppressWarnings("deprecation")
    void legacyAccountSettersCreateTheFirstEntry() throws Exception {
        PaymentDetails details = new PaymentDetails()
                .setPaymentAccountIdentifier("DE89370400440532013000").setPaymentAccountName("Muster Lieferant GmbH").setBic("COBADEFFXXX");

        assertEquals(List.of(new PaymentAccount().setPaymentAccountIdentifier("DE89370400440532013000").setPaymentAccountName("Muster Lieferant GmbH").setBic("COBADEFFXXX")),
                details.getPaymentAccounts());
        assertEquals("DE89370400440532013000", details.getPaymentAccountIdentifier());
        assertEquals("Muster Lieferant GmbH", details.getPaymentAccountName());
        assertEquals("COBADEFFXXX", details.getBic());
        assertEquals("{\"paymentAccounts\":[{\"paymentAccountIdentifier\":\"DE89370400440532013000\",\"paymentAccountName\":\"Muster Lieferant GmbH\",\"bic\":\"COBADEFFXXX\"}]}",
                mapper.writeValueAsString(details));
    }

    @Test
    @SuppressWarnings("deprecation")
    void legacyAccountSettersUpdateTheExistingFirstEntry() {
        PaymentDetails details = new PaymentDetails()
                .addPaymentAccount(new PaymentAccount().setPaymentAccountIdentifier("DE89370400440532013000"))
                .addPaymentAccount(new PaymentAccount().setPaymentAccountIdentifier("DE02120300000000202051"))
                .setBic("COBADEFFXXX");

        assertEquals(2, details.getPaymentAccounts().size());
        assertEquals("COBADEFFXXX", details.getPaymentAccounts().get(0).getBic());
        assertNull(details.getPaymentAccounts().get(1).getBic());
        assertEquals("DE89370400440532013000", details.getPaymentAccountIdentifier());
        assertEquals("COBADEFFXXX", details.getBic());
    }

    @Test
    @SuppressWarnings("deprecation")
    void legacyAccountGettersReadNullAndNullSettersCreateNoEntry() {
        PaymentDetails details = new PaymentDetails().setPaymentAccountIdentifier(null).setBic(null);

        assertNull(details.getPaymentAccounts());
        assertNull(details.getPaymentAccountIdentifier());
        assertNull(details.getPaymentAccountName());
        assertNull(details.getBic());
        assertNull(details.setPaymentAccounts(List.of()).getBic());
    }

    @Test
    void emailMessageOmitsUnsetFieldsAndRoundTrips() throws Exception {
        EmailMessage required = EmailMessage.of("invoices@example.com", "ap@example.org");
        assertEquals("{\"from\":\"invoices@example.com\",\"to\":\"ap@example.org\"}", mapper.writeValueAsString(required));

        EmailMessage original = EmailMessage.of("invoices@example.com", "ap@example.org")
                .setFromName("Billing")
                .addCc("cc@example.org")
                .addBcc("bcc@example.org")
                .setReplyTo("help@example.com")
                .setSubject("Rechnung RE-2026-001")
                .setMessage("Guten Tag");

        EmailMessage copy = mapper.readValue(mapper.writeValueAsBytes(original), EmailMessage.class);

        assertEquals(original, copy);
        assertEquals(original.hashCode(), copy.hashCode());
    }

    @Test
    void emailMessageToStringRevealsNoAddressOrText() {
        String printed = EmailMessage.of("invoices@example.com", "ap@example.org")
                .setFromName("Billing")
                .addCc("cc@example.org")
                .addBcc("bcc@example.org")
                .setReplyTo("help@example.com")
                .setSubject("Rechnung RE-2026-001")
                .setMessage("Guten Tag")
                .toString();

        for (String secret : List.of("invoices@example.com", "ap@example.org", "Billing", "cc@example.org",
                "bcc@example.org", "help@example.com", "Rechnung RE-2026-001", "Guten Tag")) {
            assertFalse(printed.contains(secret), secret);
        }
    }

    @Test
    void retryAfterParsing() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-09T12:00:00Z"), ZoneOffset.UTC);
        assertEquals(Duration.ofSeconds(7), RetryAfter.parse(" 7 ", clock));
        assertEquals(Duration.ZERO, RetryAfter.parse("Fri, 09 Oct 2026 11:00:00 GMT", clock));
        assertEquals(null, RetryAfter.parse("soon", clock));
        assertEquals(null, RetryAfter.parse("-3", clock));
        assertEquals(null, RetryAfter.parse(null, clock));
    }
}
