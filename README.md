# Mock Jutsu Core - Java

[![Build](https://github.com/altansayan/mock-jutsu-java/actions/workflows/build.yml/badge.svg)](https://github.com/altansayan/mock-jutsu-java/actions)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.altansayan/mockjutsu?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.altansayan/mockjutsu)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-blue)](https://adoptium.net/)

**Zero-dependency** Java library for generating realistic mock data - 390+ types across identity, financial, telecom, health, IoT, cryptography, and more.

Generate all the realistic mock data you need for your Java and Java test projects (Unit Tests, Integration Tests, and Test Automation) with a single library. National IDs, card numbers, IBANs, JWTs, IP addresses, medical records, IoT messages, and more: 390+ data types, zero external dependencies, algorithmically verified outputs.

Java implementation of [Mock Jutsu](https://github.com/altansayan/mock-jutsu-api) (Python/PyPI).

---

## Installation

### Requirements

| Tool | Minimum Version |
|------|----------------|
| Java | 17+ |
| Maven | 3.8+ |
| Gradle | 7.0+ |

### Maven

```xml
<dependency>
  <groupId>io.github.altansayan</groupId>
  <artifactId>mockjutsu</artifactId>
  <version>1.1.0</version>
</dependency>
```

Make sure your `pom.xml` targets Java 17+:

```xml
<properties>
  <maven.compiler.source>17</maven.compiler.source>
  <maven.compiler.target>17</maven.compiler.target>
</properties>
```

### Gradle

```groovy
implementation 'io.github.altansayan:mockjutsu:1.1.0'
```

Make sure your `build.gradle` targets Java 17+:

```groovy
java {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}
```

---

## Imports

Add these to the top of your Java file. Only include the qualifier enums you actually use.

```java
// ── Core (required) ───────────────────────────────────────────────────────
import static io.github.altansayan.mockjutsu.MockJutsu.*;            // generate(), bulk(), builders + all 390 DataType constants
import static io.github.altansayan.mockjutsu.enums.MockJutsuLocale.*; // TR, US, DE, GB, FR, RU

// ── Qualifier enums (add as needed) ──────────────────────────────────────
import static io.github.altansayan.mockjutsu.enums.Network.*;        // VISA, MC, AMEX, TROY, MIR, JCB, DISCOVER, UNIONPAY, MAESTRO, DINERS, RUPAY
import static io.github.altansayan.mockjutsu.enums.Gender.*;         // MALE, FEMALE
import static io.github.altansayan.mockjutsu.enums.HashAlgorithm.*;  // MD5, SHA1, SHA224 … SHA512, SHA3_224 … SHA3_512, CRC32, ADLER32, CRC16
import static io.github.altansayan.mockjutsu.enums.ColorFormat.*;    // HEX, RGB, HSL, NAME
import static io.github.altansayan.mockjutsu.enums.Carrier.*;        // USPS, UPS, FEDEX, DHL (parcel tracking)
import static io.github.altansayan.mockjutsu.enums.CryptoCurrency.*; // BTC, ETH
import static io.github.altansayan.mockjutsu.enums.AccountType.*;    // CHECKING, SAVINGS, CURRENT, BUSINESS_CHECKING, MONEY_MARKET, CD, INVESTMENT
```

> **Tip:** Your IDE (IntelliJ / VS Code) will suggest missing static imports automatically as you type.

---

## Quick Start

### String - Dynamic / Scriptable

```java
import io.github.altansayan.mockjutsu.MockJutsu;
import java.util.List;

// Identity
String tckn  = MockJutsu.generate("tckn",  "TR");   // 11-digit Turkish national ID
String ssn   = MockJutsu.generate("ssn",   "US");   // XXX-XX-XXXX
String iban  = MockJutsu.generate("iban",  "DE");   // DE + 20 digits, MOD-97 valid
String email = MockJutsu.generate("email", "TR");

// Card numbers (with network qualifier)
String visa  = MockJutsu.generate("cardnum", "TR", "visa");
String amex  = MockJutsu.generate("cardnum", "TR", "amex");
String troy  = MockJutsu.generate("cardnum", "TR", "troy");

// Bulk
List<String> cards = MockJutsu.bulk("cardnum", "TR", 100);
```

### Enum - Fully Qualified, No Static Imports Needed

```java
import io.github.altansayan.mockjutsu.MockJutsu;
import io.github.altansayan.mockjutsu.enums.DataType;
import io.github.altansayan.mockjutsu.enums.MockJutsuLocale;
import io.github.altansayan.mockjutsu.enums.Network;
import io.github.altansayan.mockjutsu.enums.Gender;

String card  = MockJutsu.generate(DataType.CARDNUM,  MockJutsuLocale.TR, Network.VISA);
String name  = MockJutsu.generate(DataType.FULLNAME, MockJutsuLocale.TR, Gender.MALE);
String iban  = MockJutsu.generate(DataType.IBAN,     MockJutsuLocale.DE);
String tckn  = MockJutsu.generate(DataType.TCKN,     MockJutsuLocale.TR);
```

### Fluent Builder - Type-Safe, IDE Autocomplete

```java
import static io.github.altansayan.mockjutsu.enums.MockJutsuLocale.*;
import static io.github.altansayan.mockjutsu.enums.Network.*;
import static io.github.altansayan.mockjutsu.enums.Gender.*;

// Card number
String card = MockJutsu.cardnum()
    .locale(TR)
    .network(VISA)
    .generate();

// IBAN
String iban = MockJutsu.iban()
    .country(DE)
    .generate();

// Bulk
List<String> ibanList = MockJutsu.iban()
    .locale(TR)
    .bulk(50);

// Full name with gender
String name = MockJutsu.fullname()
    .locale(TR)
    .gender(MALE)
    .generate();
```

### Masker - 1. Mask An Existing Value

```java
// PCI DSS (6-digit BIN visible + last 4)
MockJutsu.masker(DataType.CARDNUM,       "4532015112830366");             // → "4532 01** **** 0366"

// ISO/IEC 7812:2017 - 8-digit BIN masking
MockJutsu.masker("cardnum_bin8",          "4532015112830366");             // → "4532 0151 **** 0366"

// KVKK / GDPR
MockJutsu.masker(DataType.TCKN,         "12345678901");                   // → "12*******01"
MockJutsu.masker(DataType.IBAN,         "TR330006100519786457841326");    // → "TR33 **** **** **** **** **13 26"
MockJutsu.masker(DataType.EMAIL,        "john@example.com");              // → "jo***@example.com"
MockJutsu.masker(DataType.PHONE,        "+905321234567");                 // → "+90 *** *** ** 67"
MockJutsu.masker(DataType.ADDRESS_FULL, "Bagdat Caddesi No:45 Kadikoy"); // → "B*** C*** N*** K***"
```

### Masker - 2. Generate + Mask In One Call

```java
// Generates an algorithmically valid value, then masks it - equivalent to CLI --mask flag
MockJutsu.generateMasked(DataType.CARDNUM,       TR); // → "4532 01** **** 0366"       (PCI DSS)
MockJutsu.generateMasked(DataType.TCKN,          TR); // → "47*******83"              (KVKK)
MockJutsu.generateMasked(DataType.IBAN,          DE); // → "DE79 **** **** **** **19 74" (SEPA)
MockJutsu.generateMasked(DataType.EMAIL,         TR); // → "jo***@example.com"        (GDPR)
MockJutsu.generateMasked(DataType.PHONE,         TR); // → "+90 *** *** ** 67"        (E.164)
MockJutsu.generateMasked(DataType.ADDRESS_FULL,  TR); // → "A*** S*** 1*** K***"      (GDPR)
MockJutsu.generateMasked(DataType.SSN,           US); // → "***-**-6789"              (GLBA)
```

### Invalid Input

Nothing falls back to a default. An unknown type, locale or qualifier throws an exception that says what is wrong:

```java
MockJutsu.generate("cardnum", "TR", "mastercard"); // → a Mastercard number
MockJutsu.generate("cardnum", "TR", "xyz");        // → InvalidParameterException: Unknown card network 'xyz'. Allowed: ...
MockJutsu.generate("cardnumber", "TR");            // → UnknownDataTypeException
```

> 💬 **Using Mock Jutsu at work?** I'd love to hear about it. [Open an issue](https://github.com/altansayan/mock-jutsu-api/issues/new?title=How%20we%20use%20Mock%20Jutsu) and tell me your use case. No company name needed.

---

## Supported Types (390+)

| Category | Types |
|----------|-------|
| **Identity** | `tckn`, `ssn`, `nin`, `vkn`, `passport`, `license`, `firstname`, `lastname`, `fullname`, `birthdate`, `age`, `gender` + 30 more |
| **Financial** | `cardnum`, `iban`, `cvv3`, `cvv4`, `expiry`, `pin`, `balance`, `credit_score`, `sepa_qr`, `emv_qr_p2p` + 10 more |
| **Banking** | `swift`, `bic`, `sort_code`, `routing_number`, `bank_name`, `iban`, `micr_line`, `account_number` + 10 more |
| **Telecom** | `imei`, `imei2`, `iccid`, `imsi`, `msisdn` |
| **Health** | `nhs_number`, `icd10`, `npi`, `blood_type`, `hl7_message`, `fhir_patient`, `dicom_uid` |
| **Security** | `password`, `password_hash`, `cef_log`, `x509_cert`, `pcap_hex`, `cve_id` |
| **Crypto** | `btc_address`, `eth_address`, `mnemonic`, `tx_hash`, `block_hash`, `btc_wallet`, `eth_wallet`, `sol_wallet` |
| **Markets** | `isin`, `cusip`, `sedol`, `lei`, `fix_message`, `ohlcv_candles`, `market_tick`, `forex_pair` |
| **Identity (Intl)** | `br_cpf`, `br_cnpj`, `in_pan`, `in_aadhaar`, `cn_ric`, `mx_curp`, `kr_rrn`, `it_codicefiscale` + 30 more |
| **IoT** | `rfid_uid`, `epc`, `nfc_uid`, `mqtt_payload`, `lora_packet`, `apdu` |
| **Location** | `latitude`, `longitude`, `timezone`, `country_code`, `coordinates` |
| **Commerce** | `ean13`, `ean8`, `upca`, `isbn13`, `vin`, `invoice_number`, `sku`, `order_id` |
| **Meta** | `uuid`, `jwt`, `bearertoken`, `ipv4`, `ipv6`, `useragent`, `mac_address`, `api_key` |
| **Payments** | `swift_mt103`, `pain001`, `nacha_ach`, `sepa_mandate`, `fedwire` |
| **Compliance** | `pep_status`, `aml_risk_rating`, `kyc_document_type`, `consent_id`, `sanctions_hit` |
| **Automotive** | `can_frame`, `obd2_response`, `vin` |
| **Aviation** | `iata_ticket`, `pnr_code`, `imo_number`, `mrz_td3`, `mrz_td1` |
| **FIDO2/OIDC** | `webauthn_credential`, `fido2_assertion`, `oidc_token`, `jwks` |
| **Other** | `prometheus_metrics`, `nmea_gpgga`, `tle_satellite`, `ohlcv_candles`, `quaternion`, `ubl_invoice` |

---

<div align="center">

## Supported Locales

| Locale | Language | HOW-TO |
|:------:|:--------:|:------:|
| **TR** | Türkçe | [View docs](https://altansayan.github.io/mock-jutsu-api/HOW-TO/TR/HOW-TO-MockJutsu-TR.html) |
| **US** | English (US) | [View docs](https://altansayan.github.io/mock-jutsu-api/HOW-TO/EN/HOW-TO-MockJutsu-EN.html) |
| **GB** | English (UK) | [View docs](https://altansayan.github.io/mock-jutsu-api/HOW-TO/UK/HOW-TO-MockJutsu-UK.html) |
| **DE** | Deutsch | [View docs](https://altansayan.github.io/mock-jutsu-api/HOW-TO/DE/HOW-TO-MockJutsu-DE.html) |
| **FR** | Français | [View docs](https://altansayan.github.io/mock-jutsu-api/HOW-TO/FR/HOW-TO-MockJutsu-FR.html) |
| **RU** | Русский | [View docs](https://altansayan.github.io/mock-jutsu-api/HOW-TO/RU/HOW-TO-MockJutsu-RU.html) |

</div>

---

<div align="center">

## Algorithm Guarantees

| Algorithm | Standard | Status |
|:---------:|:--------:|:------:|
| Luhn | ISO/IEC 7812 | ✅ Verified |
| IBAN MOD-97 | ISO 13616 | ✅ Verified |
| TCKN | Turkish MERNİS | ✅ Verified |
| NHS Modulo-11 | UK NHS | ✅ Verified |
| EAN-13 checksum | GS1 | ✅ Verified |
| NMEA checksum | NMEA 0183 | ✅ Verified |
| PIN Block Format 0/3 | ISO 9564 | ✅ Verified |
| EMV ARQC/IAD | EMV 4.3 | ✅ Verified |
| ISO 8583 bitmap | ISO 8583 | ✅ Verified |
| ISIN Luhn | ISO 6166 | ✅ Verified |
| CUSIP check digit | CUSIP | ✅ Verified |
| SEDOL check digit | LSE | ✅ Verified |
| LEI MOD-97 | ISO 17442 | ✅ Verified |
| BTC Base58Check | BIP-16 | ✅ Verified |
| ETH EIP-55 | EIP-55 | ✅ Verified |
| MRZ check digit | ICAO 9303 | ✅ Verified |

</div>

---

## Changelog

See [GitHub Releases](https://github.com/altansayan/mock-jutsu-java/releases) for the full version history.

| Version | Highlights |
|---------|-----------|
| 1.1.0 | Spec-audit fixes (card IIN ranges incl. Mastercard 2-series, JCB, Diners, RuPay; NPI; FIGI; ISBN-13; USPS Pub 199 check digit; EMV QR ASCII). **Invalid input now throws** `UnknownDataTypeException` / `InvalidParameterException` instead of returning `"ERROR: ..."` or silently falling back (e.g. unknown network → Visa). Second audit (2026-12-11, rule-by-rule against each standard): canonical IBAN with national check digits (FR RIB keys were wrong), SEPA QR RF line, NACHA control totals, camt.053 official-XSD layout, PIN block Format 3 fill A–F, German RVNR (12 chars, correct weights), embossable cardholder names, ISIN/NSIN national schemes, ISO 8583 DE90 reversal, EMV MPM mandatory fields, century encoding in national IDs, real IMEI RBIs, assigned ISBN ranges, VIN WMI = make, **`apdu`, `ir_*`, `ndef_*`, `nfc_tag`, `rfid_tag`, `vehicle` now return JSON** (were Python-repr strings), `taxid` is locale-aware, MRZ `lines` is a JSON array with transliterated names. Outside-in audit (2026-12-22): **masking fails closed** (unknown type throws, unrecognised value is masked generically) and covers IBANs inside `camt053`/`mt940`/`pain001`/`sepa_*`/`transaction` plus 15 types that stayed readable (`jwt`, `api_key`, `nationalid`, …), also on a Turkish JVM; output no longer depends on the JVM locale (Arabic/Persian digits); UPS and FedEx check digits; one-sided `age()`/`balance()`/`dateRange()` builders keep the given side; `pain001`/`sepa_mandate` follow the locale; `patronymic` is never empty; **enum `of()` and typed overloads throw** on unknown values or foreign types instead of using a default; `Carrier.DHL`; faster wallets. E-mail and host names use reserved `example.*` domains only; `ubl_invoice` passes the GİB UBL-TR schematron (invoice number, type, withholding, exemption); `reverse_regex` supports backreferences and lookarounds and throws instead of returning a non-match; `x509_cert` pairs algorithm, key size and CA and uses fictional CAs; wallets, policy and claim numbers are masked; `username`, `email`, `policy_number` rarely repeat; `public_ip` never from 100.64.0.0/10; the 34 locale constants without data are deprecated. CI checks the JAR's output, masking and every parameter against the spec-rule catalogue of mock-jutsu-api. |
| 1.0.0 | Initial release - 390+ types, fluent builders, masker, regulation-compliant output |

---

## Related

- **Python / CLI / API**: [mock-jutsu-api](https://github.com/altansayan/mock-jutsu-api) - `pip install mockjutsu`
- **JMeter Plugin**: [mock-jutsu-jmeter](https://github.com/altansayan/mock-jutsu-jmeter)
- **PyPI**: [mockjutsu](https://pypi.org/project/mockjutsu/)

---

## Contributing

Contributions are welcome! To add a new data type or fix a bug:

1. Fork the repository
2. Add your generator in the relevant `src/main/java/.../generators/` class
3. Register the type key in `Registry.java`
4. Add a test in `TypeCoverageTest.java` or `AlgorithmTest.java`
5. Open a pull request

Please make sure all 1000+ existing tests pass before submitting: `mvn test`

---

## ⚖️ Legal Disclaimer

Generated data is **entirely synthetic** and for development/testing environments only.

- Do not submit to real financial, government, or telecom production systems.
- Generated IBANs, card numbers, and national IDs are mathematically valid but **do not belong to real entities**.

---
<div align="center">

## 💝 Support Mock Jutsu

<div align="center">

Mock Jutsu is **free and open-source**. If it saved you hours of test data setup, consider buying me a coffee ☕

*"Every cup of coffee = one more data type."* 🥷

| Network | Address |
|---------|---------|
| Ξ Ethereum (ETH) | `0x8D2fF0a795E3a19D41758Cb9b4451C39D528BbAF` |

*This section will be updated with our sponsors.*

---

If mock-jutsu-java saved you from debugging a "valid-looking but broken" test ID, please leave a ⭐!

Released under the [MIT License](LICENSE) • Copyright © 2026 [Altan Sezer Ayan - A.S.A](https://github.com/altansayan)

</div>
