package com.microgames.fallenempire.broadcast;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Primer mensaje de la línea de emisiones (solo si la tabla está vacía). */
@Configuration
public class BroadcastSeeder {

    static final String FIRST_TIP = "Si no te ven, no te pueden disparar.";

    @Bean
    CommandLineRunner seedBroadcasts(BroadcastRepository broadcasts) {
        return args -> {
            if (broadcasts.count() == 0) {
                Broadcast b = new Broadcast();
                b.setText(FIRST_TIP);
                b.setKind(BroadcastKind.TIP);
                broadcasts.save(b);
            }
        };
    }
}
