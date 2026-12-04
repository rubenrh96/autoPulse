package com.mantenimiento.springItv.services;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Arranque solo para los tests de repositorio (@DataJpaTest) de este paquete, por lo mismo que
 * AplicacionPruebasWeb: el @ComponentScan de SpringItvApplication se salta el filtro del test y
 * carga controladores y seguridad. Entidades y repositorios se indican a mano porque no cuelgan
 * de este paquete.
 */
@SpringBootApplication(scanBasePackages = "com.mantenimiento.springItv")
@EntityScan("com.mantenimiento.springItv.entities")
@EnableJpaRepositories("com.mantenimiento.springItv.repositories")
class AplicacionPruebasJpa {
}
