package com.bibliotech.security;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.util.logging.Logger;

/** Charge la configuration JAAS au démarrage de l'application (preuve dans les logs). */
@WebListener
public class JaasInitializer implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(JaasInitializer.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        String source = JaasConfig.charger();
        LOG.info("JAAS : configuration chargée depuis " + source
                + " (scénarios " + JaasConfig.LOGIN + " et " + JaasConfig.TOKEN + ")");
    }
}