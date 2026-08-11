package com.omerfarukteam.footballteamservice.logging;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SensitiveDataMasker - kimlik numarasi maskeleme")
class SensitiveDataMaskerTest {

    @Test
    @DisplayName("11 haneli kimlik numarasi maskelenir")
    void masksNationalId() {
        assertThat(SensitiveDataMasker.mask("/api/players?nationalId=12345678901"))
                .isEqualTo("/api/players?nationalId=***********");
    }

    @Test
    @DisplayName("Ayni metindeki birden fazla kimlik maskelenir")
    void masksMultipleOccurrences() {
        assertThat(SensitiveDataMasker.mask("a=12345678901&b=98765432109"))
                .isEqualTo("a=***********&b=***********");
    }

    @ParameterizedTest
    @DisplayName("Zararsiz sayilar BOZULMAZ (asiri maskeleme hata ayiklamayi imkansiz kilar)")
    @CsvSource({
            "/api/players/12,                 /api/players/12",
            "/api/teams/9/players,            /api/teams/9/players",
            "?size=20&page=0,                 ?size=20&page=0",
            "tarih=2025-09-14,                tarih=2025-09-14",
            "id=1234567890,                   id=1234567890",
            "id=123456789012,                 id=123456789012"
    })
    void leavesHarmlessNumbersUntouched(String input, String expected) {
        assertThat(SensitiveDataMasker.mask(input)).isEqualTo(expected);
    }

    @Test
    @DisplayName("null ve bos deger guvenli")
    void handlesNullAndEmpty() {
        assertThat(SensitiveDataMasker.mask(null)).isNull();
        assertThat(SensitiveDataMasker.mask("")).isEmpty();
    }
}
