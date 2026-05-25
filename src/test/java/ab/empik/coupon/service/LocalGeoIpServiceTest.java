package ab.empik.coupon.service;

import ab.empik.coupon.exception.CountryResolutionException;
import com.maxmind.geoip2.DatabaseReader;
import com.maxmind.geoip2.exception.AddressNotFoundException;
import com.maxmind.geoip2.model.CountryResponse;
import com.maxmind.geoip2.record.Country;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LocalGeoIpServiceTest {

    @Mock
    private DatabaseReader databaseReader;

    private LocalGeoIpService localGeoIpService;

    @BeforeEach
    void setUp() {
        localGeoIpService = new LocalGeoIpService(databaseReader);
    }

    @Test
    void shouldReturnPlForLocalhostAnd127001() {
        assertEquals("PL", localGeoIpService.resolveCountry("127.0.0.1"));
        assertEquals("PL", localGeoIpService.resolveCountry("0:0:0:0:0:0:0:1"));
        assertEquals("PL", localGeoIpService.resolveCountry("localhost"));
    }

    @Test
    void shouldResolveCountryFromDatabaseReader() throws Exception {
        CountryResponse mockResponse = mock(CountryResponse.class);
        Country mockCountry = mock(Country.class);
        when(mockCountry.getIsoCode()).thenReturn("IT");
        when(mockResponse.getCountry()).thenReturn(mockCountry);

        when(databaseReader.country(any(InetAddress.class))).thenReturn(mockResponse);

        String result = localGeoIpService.resolveCountry("8.8.8.8");
        assertEquals("IT", result);
    }

    @Test
    void shouldReturnUnknownOnAddressNotFoundException() throws Exception {
        when(databaseReader.country(any(InetAddress.class))).thenThrow(new AddressNotFoundException("Not found"));

        String result = localGeoIpService.resolveCountry("8.8.8.8");
        assertEquals("UNKNOWN", result);
    }

    @Test
    void shouldThrowCountryResolutionExceptionOnDatabaseReaderFailure() throws Exception {
        when(databaseReader.country(any(InetAddress.class))).thenThrow(new RuntimeException("IO Error"));

        assertThrows(CountryResolutionException.class, () -> localGeoIpService.resolveCountry("8.8.8.8"));
    }

    @Test
    void shouldThrowCountryResolutionExceptionIfIsoCodeIsBlank() throws Exception {
        CountryResponse mockResponse = mock(CountryResponse.class);
        Country mockCountry = mock(Country.class);
        when(mockCountry.getIsoCode()).thenReturn(""); // Blank iso code
        when(mockResponse.getCountry()).thenReturn(mockCountry);

        when(databaseReader.country(any(InetAddress.class))).thenReturn(mockResponse);

        assertThrows(CountryResolutionException.class, () -> localGeoIpService.resolveCountry("8.8.8.8"));
    }
}
