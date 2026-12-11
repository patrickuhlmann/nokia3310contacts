package ch.uhlme;

import ezvcard.Ezvcard;
import ezvcard.VCard;
import ezvcard.VCardVersion;
import ezvcard.ValidationWarnings;
import ezvcard.parameter.EmailType;
import ezvcard.property.Categories;
import ezvcard.property.Email;
import ezvcard.property.Nickname;
import ezvcard.property.ProductId;
import java.io.FileDescriptor;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Iterator;
import java.util.List;

/** Converts a vcf from nextcloud (v4) to vcf for Nokia 3310 (v2.1). */
public class Application {
  private static final String ANSI_RESET = "\u001B[0m";
  private static final String ANSI_RED = "\u001B[31m";
  private static final String ANSI_GREEN = "\u001B[32m";
  private static final String ANSI_YELLOW = "\u001B[33m";
  /** Console output of this command line tool (not a log, hence no logger). */
  private static final PrintStream OUT =
      new PrintStream(new FileOutputStream(FileDescriptor.out), true, Charset.defaultCharset());
  private static final int NUMBER_OF_ARGUMENTS = 2;
  private static final int NUMBER_OF_SUPPORTED_EMAIL_ADDR = 1;

  /**
   * Entry point of the application.
   *
   * @param args first element is the inputPath, second the outputPath
   */
  public static void main(String[] args) {
    if (args.length != NUMBER_OF_ARGUMENTS) {
      OUT.println("Usage <inputPath> <outputPath>");
      return;
    }
    try {
      Application.convert(args[0], args[1]);
    } catch (IOException e) {
      OUT.println(ANSI_RED + e.getMessage() + ANSI_RESET);
    }
  }

  private static void convert(String input, String output) throws IOException {
    Path inputPath = Paths.get(input);
    if (!Files.exists(inputPath)) {
      throw new FileNotFoundException("Input file doesn't exist!");
    }
    Path outputPath = Paths.get(output);

    convert(inputPath, outputPath);
  }

  private static void convert(Path input, Path output) throws IOException {
    List<VCard> vcards = parse(input);

    OUT.println("input vCards size = " + vcards.size());
    OUT.println(
        "the conversion will remove the following properties: PRODID, CATEGORIES, NICKNAME");
    OUT.println(
        "Nokia 3310 only supports one email thus only the first one will be kept"
        + " and all others removed");
    OUT.println(
        "it will convert emails of all types to type INTERNET for compatibility reasons");
    OUT.println("if there are additional validation problems, they will be printed");

    Iterator<VCard> it = vcards.iterator();
    while (it.hasNext()) {
      VCard vcard = it.next();
      vcard.setVersion(VCardVersion.V2_1);
      vcard.setProductId((ProductId) null);
      vcard.setCategories((Categories) null);
      vcard.setNickname((Nickname) null);
      if (vcard.getEmails().size() > NUMBER_OF_SUPPORTED_EMAIL_ADDR) {
        OUT.println(
            ANSI_YELLOW + "Only one email is supported by nokia. Only keep the first" + ANSI_RESET);
        for (Email mail : vcard.getEmails()) {
          OUT.println(ANSI_YELLOW + mail + ANSI_RESET);
        }
        OUT.println("\n");
        Email first = vcard.getEmails().get(0);
        vcard.getEmails().clear();
        vcard.getEmails().add(first);
      }

      if (!vcard.getEmails().isEmpty()) {
        Email email = vcard.getEmails().get(0);
        email.getTypes().clear();
        email.getTypes().add(EmailType.INTERNET);
      }

      ValidationWarnings warnings = vcard.validate(VCardVersion.V2_1);
      if (!warnings.toString().isBlank()) {
        OUT.println(ANSI_YELLOW + "Validaton error (entry skipped)" + ANSI_RESET);
        OUT.println(vcard);
        it.remove();
        OUT.println(ANSI_YELLOW + warnings + ANSI_RESET);
        OUT.println("\n");
      }
    }

    try {
      Ezvcard.write(vcards).go(Files.newOutputStream(output));
    } catch (IOException e) {
      throw new IOException("Failed to write output file: ", e);
    }

    OUT.println(ANSI_GREEN + "Successfully wrote output file" + ANSI_RESET);
  }

  private static List<VCard> parse(Path input) throws IOException {
    try {
      return Ezvcard.parse(input).all();
    } catch (IOException e) {
      throw new IOException("Failed to read input file: ", e);
    }
  }
}
