package com.biltuthyrning;

import com.biltuthyrning.model.Car;
import com.biltuthyrning.repository.CarRepository;
import com.biltuthyrning.service.FleetSyncService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** @author Robert Andersson Kopler */
class DataInitializerTest {

    private final CarRepository repo = mock(CarRepository.class);

    @Test
    void tomDatabasFarHelaBasflottan() {
        when(repo.findAll()).thenReturn(List.of());

        DataInitializer.sparaBasflottan(repo);

        verify(repo, times(10)).save(any());
    }

    @Test
    void gammalLokalDatabasFarSammaPrisOchMotorSomWebben() {
        // Så såg raden ut när schema.sql lade in den: 1 299 kr lokalt, 1 499 kr på webben
        Car xc90 = new Car("Volvo XC90", "2025", "1.5L", new BigDecimal("1299.00"));
        when(repo.findAll()).thenReturn(List.of(xc90));

        DataInitializer.sparaBasflottan(repo);

        verify(repo).save(xc90);
        assertThat(xc90.getDailyRate()).isEqualByComparingTo("1499");
        assertThat(xc90.getEngine()).isEqualTo("1.5L B5");
    }

    @Test
    void rattFlottaSkrivsInteOm() {
        when(repo.findAll()).thenReturn(DataInitializer.basflotta());

        DataInitializer.sparaBasflottan(repo);

        verify(repo, never()).save(any());
    }

    @Test
    void sparadLaddhybridRattasMenElbilenRorsInte() {
        Car kuga = new Car("Ford Kuga PHEV", "–", "El · 2,57 kWh/mil", FleetSyncService.priceFor("Ford Kuga PHEV", "elbil"));
        Car fiat = new Car("Fiat 500e", "–", "El · 1,12 kWh/mil", FleetSyncService.priceFor("Fiat 500e", "elbil"));
        when(repo.findAll()).thenReturn(List.of(kuga, fiat));

        DataInitializer.rattaDeladeBilar(repo);
        DataInitializer.rattaDeladeBilar(repo); // nästa start ska inte skriva om något

        verify(repo, times(1)).save(kuga);
        verify(repo, never()).save(fiat);
        assertThat(kuga.getEngine()).isEqualTo("Laddhybrid · 2,57 kWh/mil");
        assertThat(kuga.getDailyRate()).isEqualByComparingTo(FleetSyncService.priceFor("Ford Kuga PHEV", "laddhybrid"));
    }
}
