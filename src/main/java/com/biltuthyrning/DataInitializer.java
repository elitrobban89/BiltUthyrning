package com.biltuthyrning;

import com.biltuthyrning.model.Booking;
import com.biltuthyrning.model.Car;
import com.biltuthyrning.model.User;
import com.biltuthyrning.repository.BookingRepository;
import com.biltuthyrning.repository.CarRepository;
import com.biltuthyrning.repository.UserRepository;
import com.biltuthyrning.service.FleetSyncService;
import com.biltuthyrning.service.UserService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** @author Robert Andersson Kopler */
@Configuration
public class DataInitializer {

    /** Målstorlek för flottan — basflottan (10 Volvo) fylls upp med bilar ur den delade databasen. */
    static final int FLEET_TARGET = 100;

    /** Demolösenordet för admin. Det är meningen att det syns (post-it-lappen på inloggningssidan). */
    static final String DEMO_ADMIN_PASSWORD = "admin234";

    /** Den kurerade basflottan med handsatta priser, enda stället den står på. */
    static List<Car> basflotta() {
        return List.of(
            Car.builder().model("Volvo XC40").year("2023").engine("B4 AWD").dailyRate(new BigDecimal("899.00")).build(),
            Car.builder().model("Volvo S90").year("2023").engine("B5 AWD").dailyRate(new BigDecimal("1299.00")).build(),
            Car.builder().model("Volvo V90").year("2022").engine("2.0L B4").dailyRate(new BigDecimal("1099.00")).build(),
            Car.builder().model("Volvo XC90").year("2025").engine("1.5L B5").dailyRate(new BigDecimal("1499.00")).build(),
            Car.builder().model("Volvo EX60 P6").year("2025").engine("El — 300 kW").dailyRate(new BigDecimal("1199.00")).build(),
            Car.builder().model("Volvo XC60 B4").year("2024").engine("2.0L B4 Mild Hybrid").dailyRate(new BigDecimal("999.00")).build(),
            Car.builder().model("Volvo XC60 D5").year("2022").engine("2.0L D5 Diesel").dailyRate(new BigDecimal("949.00")).build(),
            Car.builder().model("Volvo EX30 Twin Motor").year("2024").engine("El — 315 kW Twin Motor").dailyRate(new BigDecimal("1099.00")).build(),
            Car.builder().model("Volvo V60 B6").year("2023").engine("3.0L B6 Bensin + dragkrok").dailyRate(new BigDecimal("1199.00")).build(),
            Car.builder().model("Volvo XC60 T8 Recharge").year("2024").engine("T8 Laddhybrid — 340 kW").dailyRate(new BigDecimal("1349.00")).build()
        );
    }

    /**
     * Lägger in de basbilar som saknas och rättar motor och pris på dem som finns. Lokala databaser
     * från före 2026-12-19 fick fyra av bilarna ur schema.sql, med andra motorer och ett annat XC90-pris.
     */
    static void sparaBasflottan(CarRepository carRepository) {
        Map<String, Car> finns = carRepository.findAll().stream()
            .collect(Collectors.toMap(Car::getModel, c -> c, (forsta, andra) -> forsta));
        for (Car bas : basflotta()) {
            Car sparad = finns.get(bas.getModel());
            if (sparad == null) {
                carRepository.save(bas);
            } else if (!bas.getEngine().equals(sparad.getEngine())
                    || bas.getDailyRate().compareTo(sparad.getDailyRate()) != 0) {
                sparad.setEngine(bas.getEngine());
                sparad.setDailyRate(bas.getDailyRate());
                carRepository.save(sparad);
            }
        }
    }

    /**
     * Rättar drivmedel och pris på delade bilar (year "–") vid boot, så regeländringar når befintliga
     * rader. Laddhybrider sparade före 2026-12-25 stod som rena elbilar.
     */
    static void rattaDeladeBilar(CarRepository carRepository) {
        for (Car c : carRepository.findAll()) {
            if (!"–".equals(c.getYear())) continue;
            boolean andrad = false;
            if (c.getEngine().startsWith("El · ") && FleetSyncService.arLaddhybrid(c.getModel())) {
                c.setEngine("Laddhybrid" + c.getEngine().substring(2));
                andrad = true;
            }
            var rate = FleetSyncService.priceFor(c.getModel(), FleetSyncService.fuelFromEngine(c.getEngine()));
            if (c.getDailyRate().compareTo(rate) != 0) {
                c.setDailyRate(rate);
                andrad = true;
            }
            if (andrad) carRepository.save(c);
        }
    }

    @Bean
    public CommandLineRunner initializeData(CarRepository carRepository, BookingRepository bookingRepository,
                                            UserRepository userRepository, UserService userService,
                                            FleetSyncService fleetSyncService) {
        return args -> {
            // Demo-inlogg admin/admin234 (står på post-it-lappen på inloggningssidan).
            // En befintlig admin får lösenordet vid start, så lappen och databasen alltid stämmer.
            String demoHash = userService.hashPassword(DEMO_ADMIN_PASSWORD);
            if (userRepository.count() == 0) {
                User admin = new User();
                admin.setUsername("admin");
                admin.setPassword(demoHash);
                admin.setRole("ADMIN");
                userRepository.save(admin);
            } else {
                userRepository.findByUsername("admin")
                    .filter(u -> !demoHash.equals(u.getPassword()))
                    .ifPresent(u -> {
                        u.setPassword(demoHash);
                        userRepository.save(u);
                    });
            }

            sparaBasflottan(carRepository);

            rattaDeladeBilar(carRepository);

            // Ta bort dubbletter bland delade bilar (samma modellnamn) — behåll äldsta raden,
            // rör aldrig en bil som har bokningar
            carRepository.findAll().stream()
                .filter(c -> "–".equals(c.getYear()))
                .sorted(java.util.Comparator.comparing(Car::getId))
                .collect(Collectors.groupingBy(c -> c.getModel().toLowerCase(),
                    java.util.LinkedHashMap::new, Collectors.toList()))
                .values().stream()
                .filter(group -> group.size() > 1)
                .forEach(group -> group.stream().skip(1)
                    .filter(c -> bookingRepository.findByCar_Id(c.getId()).isEmpty())
                    .forEach(carRepository::delete));

            long count = carRepository.count();
            if (count < FLEET_TARGET) {
                List<String> existing = carRepository.findAll().stream()
                    .map(c -> c.getModel().toLowerCase())
                    .toList();
                // Hämta hela urvalet (inte bara mellanskillnaden) — de första kandidaterna
                // finns redan i DB, så ett litet fetch skulle bara ge redan sparade bilar
                fleetSyncService.fetchSharedFleet(FLEET_TARGET).stream()
                    .filter(c -> existing.stream().noneMatch(m ->
                        m.contains(c.getModel().toLowerCase()) || c.getModel().toLowerCase().contains(m)))
                    .limit(FLEET_TARGET - count)
                    .forEach(carRepository::save);
            }

            if (bookingRepository.count() == 0) {
                Car xc40 = carRepository.findAll().stream()
                    .filter(c -> c.getModel().equals("Volvo XC40"))
                    .findFirst().orElse(null);
                if (xc40 != null) {
                    Booking booking1 = new Booking();
                    booking1.setCar(xc40);
                    booking1.setCustomerName("John Doe");
                    booking1.setStartDate(LocalDate.now().plusDays(1));
                    booking1.setEndDate(LocalDate.now().plusDays(5));
                    booking1.setTotalPrice(new BigDecimal("3596.00"));
                    booking1.setStatus(Booking.BookingStatus.CONFIRMED);
                    bookingRepository.save(booking1);
                }
            }
        };
    }
}
