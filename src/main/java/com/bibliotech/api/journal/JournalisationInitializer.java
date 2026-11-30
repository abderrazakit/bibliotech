package com.bibliotech.api.journal;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.slf4j.LoggerFactory;
import org.slf4j.bridge.SLF4JBridgeHandler;

/**
 * Au démarrage de l'application : redirige java.util.logging vers SLF4J/Logback.
 * Ainsi, les Logger JUL déjà présents dans le code (ApiExceptionMapper, SanteService,
 * AuthResource...) sortent eux aussi en JSON, sans réécrire ces classes.
 */
@WebListener
public class JournalisationInitializer implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        SLF4JBridgeHandler.removeHandlersForRootLogger();
        SLF4JBridgeHandler.install();
        LoggerFactory.getLogger(JournalisationInitializer.class)
                     .info("Journalisation JSON active (Logback + pont java.util.logging)");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        SLF4JBridgeHandler.uninstall();
    }
}