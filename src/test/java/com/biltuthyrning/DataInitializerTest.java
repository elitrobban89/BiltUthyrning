package com.biltuthyrning;

import com.biltuthyrning.model.Car;
import com.biltuthyrning.repository.CarRepository;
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
}
