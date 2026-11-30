package com.bibliotech.api;

import com.bibliotech.api.doc.OpenApiPublicResource;
import com.bibliotech.api.dto.EmpruntCreateDTO;
import com.bibliotech.api.dto.EmpruntReadDTO;
import com.bibliotech.security.UtilisateurCourant;
import com.bibliotech.service.EmpruntService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Emprunts", description = "Emprunts et retours de livres")
@SecurityRequirement(name = OpenApiPublicResource.BEARER)
@ApiResponse(responseCode = "401", description = "Token manquant, invalide ou expiré")
public class EmpruntResource {

    @Inject
    EmpruntService service;

    @Context
    SecurityContext sec;

    @GET
    @Operation(summary = "Lister les emprunts",
               description = "Un USER ne voit que ses emprunts ; un ADMIN les voit tous.")
    @ApiResponse(responseCode = "200", description = "Liste des emprunts")
    public List<EmpruntReadDTO> list() {
        return service.listerPour(courant()).stream().map(EmpruntReadDTO::from).toList();
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Détail d'un emprunt (propriétaire ou ADMIN)")
    @ApiResponse(responseCode = "200", description = "L'emprunt")
    @ApiResponse(responseCode = "403", description = "Emprunt d'un autre étudiant")
    @ApiResponse(responseCode = "404", description = "Emprunt introuvable")
    public EmpruntReadDTO get(@PathParam("id") long id) {
        return EmpruntReadDTO.from(service.chercher(id, courant())
                .orElseThrow(() -> new NotFoundException("Emprunt introuvable : id=" + id)));
    }

    @POST
    @Operation(summary = "Emprunter un livre",
               description = "Un USER emprunte seulement pour lui-même ; un ADMIN pour n'importe quel étudiant.")
    @ApiResponse(responseCode = "201", description = "Emprunt créé, URL dans l'en-tête Location",
            content = @Content(schema = @Schema(implementation = EmpruntReadDTO.class)))
    @ApiResponse(responseCode = "400", description = "Données invalides (ex. durée hors 1..60)")
    @ApiResponse(responseCode = "403", description = "Emprunt pour un autre étudiant")
    @ApiResponse(responseCode = "404", description = "Livre ou étudiant introuvable")
    @ApiResponse(responseCode = "409", description = "Plus aucun exemplaire disponible")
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
    @Operation(summary = "Rendre un livre (propriétaire ou ADMIN)")
    @ApiResponse(responseCode = "200", description = "Emprunt marqué RENDU")
    @ApiResponse(responseCode = "403", description = "Emprunt d'un autre étudiant")
    @ApiResponse(responseCode = "404", description = "Emprunt introuvable")
    @ApiResponse(responseCode = "409", description = "Déjà rendu")
    public EmpruntReadDTO retour(@PathParam("id") long id) {
        return EmpruntReadDTO.from(service.enregistrerRetour(id, courant()));
    }

    private UtilisateurCourant courant() {
        return UtilisateurCourant.depuis(sec);
    }
}