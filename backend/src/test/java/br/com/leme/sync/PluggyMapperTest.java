package br.com.leme.sync;

import br.com.leme.pluggy.PluggyAccount;
import br.com.leme.pluggy.PluggyTransaction;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PluggyMapperTest {

    @Test
    void debitIsAlwaysNegativeAndCreditAlwaysPositive() {
        assertThat(PluggyMapper.signedAmount(tx("DEBIT", "45.90"))).isEqualByComparingTo("-45.90");
        assertThat(PluggyMapper.signedAmount(tx("DEBIT", "-45.90"))).isEqualByComparingTo("-45.90");
        assertThat(PluggyMapper.signedAmount(tx("CREDIT", "-3000"))).isEqualByComparingTo("3000");
        assertThat(PluggyMapper.signedAmount(tx("CREDIT", "3000"))).isEqualByComparingTo("3000");
    }

    @Test
    void unknownTypeKeepsTheOriginalSign() {
        assertThat(PluggyMapper.signedAmount(tx(null, "-12"))).isEqualByComparingTo("-12");
        assertThat(PluggyMapper.signedAmount(tx("OTHER", "12"))).isEqualByComparingTo("12");
    }

    @Test
    void keepsOnlyTheDatePart() {
        assertThat(PluggyMapper.date(tx("DEBIT", "1"))).isEqualTo(LocalDate.of(2026, 12, 1));
    }

    @Test
    void usesDefaultDescriptionWhenBlank() {
        var blank = new PluggyTransaction("tx", "acc", " ", BigDecimal.ONE, "2026-12-01", "DEBIT", null, null, null);
        assertThat(PluggyMapper.description(blank)).isEqualTo("(sem descrição)");
    }

    @Test
    void prefersBusinessNameForMerchant() {
        assertThat(PluggyMapper.merchant(withMerchant("iFood Ltda", "IFOOD"))).isEqualTo("iFood Ltda");
        assertThat(PluggyMapper.merchant(withMerchant("", "IFOOD"))).isEqualTo("IFOOD");
        assertThat(PluggyMapper.merchant(withMerchant(null, null))).isNull();
        assertThat(PluggyMapper.merchant(tx("DEBIT", "1"))).isNull();
    }

    @Test
    void prefersMarketingNameForAccount() {
        var withMarketing = new PluggyAccount("a", "BANK", null, "CONTA 123", "Nubank", null, BigDecimal.ZERO, null);
        var withoutMarketing = new PluggyAccount("a", "BANK", null, "CONTA 123", null, null, BigDecimal.ZERO, null);
        assertThat(PluggyMapper.accountName(withMarketing)).isEqualTo("Nubank");
        assertThat(PluggyMapper.accountName(withoutMarketing)).isEqualTo("CONTA 123");
    }

    private static PluggyTransaction tx(String type, String amount) {
        return new PluggyTransaction("tx", "acc", "Compra", new BigDecimal(amount), "2026-12-01T03:00:00.000Z", type, null, null, null);
    }

    private static PluggyTransaction withMerchant(String businessName, String name) {
        return new PluggyTransaction("tx", "acc", "Compra", BigDecimal.ONE, "2026-12-01", "DEBIT", null, null,
                new PluggyTransaction.Merchant(name, businessName));
    }
}
