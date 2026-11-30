package com.bibliotech.api;

import com.bibliotech.api.dto.EmpruntCreateDTO;
import com.bibliotech.api.dto.EmpruntReadDTO;
import com.bibliotech.security.UtilisateurCourant;
import com.bibliotech.service.EmpruntService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;
import java.util.List;

/**
 * Ressource REST des emprunts (utilisateur connecté obligatoire).
 *  GET  /api/emprunts                 mes emprunts (USER) / tous (ADMIN)      200
 *  GET  /api/emprunts/{id}            détail (propriétaire ou ADMIN)          200 / 403 / 404
 *  POST /api/emprunts                 emprunter (pour soi, ou ADMIN)          201 / 403 / 404 / 409
 *  POST /api/emprunts/{id}/retour     rendre (propriétaire ou ADMIN)          200 / 403 / 404 / 409
 * Les règles "qui a le droit" sont dans EmpruntService, pas ici.
 */
@Path("/emprunts")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("USER")
public class EmpruntResource {

    @Inject
    EmpruntService service;

    @Context
    SecurityContext sec;

    @GET
    public List<EmpruntReadDTO> list() {
        return service.listerPour(courant()).stream().map(EmpruntReadDTO::from).toList();
    }

    @GET
    @Path("/{id}")
    public EmpruntReadDTO get(@PathParam("id") long id) {
        return EmpruntReadDTO.from(service.chercher(id, courant())
                .orElseThrow(() -> new NotFoundException("Emprunt introuvable : id=" + id)));
    }

    @POST
    public Response create(@Valid @NotNull EmpruntCreateDTO dto, @Context UriInfo uri) {
        UtilisateurCourant courant = courant();
        Long id = service.enregistrerEmprunt(dto.livreId(), dto.etudiantId(), dto.dureeJours(), courant);
        URI location = uri.getAbsolutePathBuilder().path(String.valueOf(id)).build();
        return Response.created(location)
                       .entity(EmpruntReadDTO.from(service.chercher(id, courant).orElseThrow()))
                       .build();
    }

    /**
     * Pas de corps pour un retour : on accepte n'importe quel Content-Type
     * (sinon un client qui envoie un POST vide "form-urlencoded" reçoit un 415 injustifié).
     */
    @POST
    @Path("/{id}/retour")
    @Consumes(MediaType.WILDCARD)
    public EmpruntReadDTO retour(@PathParam("id") long id) {
        return EmpruntReadDTO.from(service.enregistrerRetour(id, courant()));
    }

    private UtilisateurCourant courant() {
        return UtilisateurCourant.depuis(sec);
    }
}