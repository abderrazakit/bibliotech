package com.bibliotech.api;

import com.bibliotech.api.dto.EmpruntCreateDTO;
import com.bibliotech.api.dto.EmpruntReadDTO;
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
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;
import java.util.List;

/**
 * Ressource REST des emprunts (utilisateur connecté obligatoire).
 *  GET  /api/emprunts                 liste                    200
 *  GET  /api/emprunts/{id}            détail                   200 / 404
 *  POST /api/emprunts                 emprunter un livre       201 / 400 / 404 / 409
 *  POST /api/emprunts/{id}/retour     enregistrer le retour    200 / 404 / 409
 * Les règles "propriétaire ou ADMIN" sont ajoutées à l'étape 7, dans le service.
 */
@Path("/emprunts")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("USER")
public class EmpruntResource {

    @Inject
    EmpruntService service;

    @GET
    public List<EmpruntReadDTO> list() {
        return service.listerTous().stream().map(EmpruntReadDTO::from).toList();
    }

    @GET
    @Path("/{id}")
    public EmpruntReadDTO get(@PathParam("id") long id) {
        return EmpruntReadDTO.from(service.chercher(id)
                .orElseThrow(() -> new NotFoundException("Emprunt introuvable : id=" + id)));
    }

    @POST
    public Response create(@Valid @NotNull EmpruntCreateDTO dto, @Context UriInfo uri) {
        Long id = service.enregistrerEmprunt(dto.livreId(), dto.etudiantId(), dto.dureeJours());
        URI location = uri.getAbsolutePathBuilder().path(String.valueOf(id)).build();
        return Response.created(location)
                       .entity(EmpruntReadDTO.from(service.chercher(id).orElseThrow()))
                       .build();
    }

    @POST
    @Path("/{id}/retour")
    public EmpruntReadDTO retour(@PathParam("id") long id) {
        return EmpruntReadDTO.from(service.enregistrerRetour(id));
    }
}