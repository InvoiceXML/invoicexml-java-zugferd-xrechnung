// Tells what a received file is, for example an attachment from an inbound mailbox: a ZUGFeRD or
// Factur-X PDF, an XRechnung or other CII or UBL invoice, a regular PDF or any other file.
// Any file type can be sent. For an e-invoice, the example then validates it with the method the
// answer points to and prints the verdict.

import com.invoicexml.zugferdxrechnung.FileUpload;
import com.invoicexml.zugferdxrechnung.InvoiceXmlApiException;
import com.invoicexml.zugferdxrechnung.ZugferdXRechnungClient;
import com.invoicexml.zugferdxrechnung.extract.ExtractMetaResponse;
import com.invoicexml.zugferdxrechnung.validation.ValidationResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

public class DetectFileType {

    // Replace these values with your own.
    private static final String API_KEY = "YOUR_API_KEY";
    private static final String FILE_PATH = "invoices/attachment.pdf"; // any file type works

    public static void main(String[] args) throws IOException {
        // Read the file first, so a wrong path stops the example before any API call.
        FileUpload file;
        try {
            Path path = Path.of(FILE_PATH);
            file = FileUpload.of(path.getFileName().toString(), Files.readAllBytes(path));
        } catch (NoSuchFileException e) {
            System.out.println("Could not find " + FILE_PATH + ".");
            System.out.println("Set FILE_PATH at the top of DetectFileType.java to a file on your machine.");
            return;
        }

        ZugferdXRechnungClient client = ZugferdXRechnungClient.create(API_KEY);

        try {
            // 1. What the file is.
            ExtractMetaResponse meta = client.extractMeta(file);
            System.out.println("Type:            " + meta.getType());
            System.out.println("E-invoice:       " + meta.isEInvoice());
            System.out.println("Syntax:          " + meta.getSyntax());
            System.out.println("Profile:         " + meta.getProfile());
            System.out.println("Validate with:   " + meta.getValidateWith());
            System.out.println("Has attachments: " + meta.hasAttachments());

            if (!meta.isEInvoice()) {
                System.out.println("The file is no e-invoice, so there is nothing to validate.");
                return;
            }

            // 2. Validate it with the method that matches the endpoint the answer names.
            ValidationResult result;
            switch (String.valueOf(meta.getValidateWith())) {
                case "/v1/validate/zugferd":
                    result = client.validateZugferd(file);
                    break;
                case "/v1/validate/xrechnung":
                    result = client.validateXRechnung(file);
                    break;
                default:
                    System.out.println("This library has no method for " + meta.getValidateWith()
                            + ". Call that endpoint of the API directly to validate the file.");
                    return;
            }
            System.out.println((result.isValid() ? "Valid" : "Not valid") + ". " + result.getDetail());
        } catch (InvoiceXmlApiException e) {
            // For example an invalid API key, or a PDF that cannot be opened.
            System.out.println("The API refused the request: " + e.getMessage());
        }
    }
}
