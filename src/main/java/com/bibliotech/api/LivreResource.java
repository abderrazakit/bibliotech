package com.bibliotech.api;

import com.bibliotech.api.dto.LivreCreateDTO;
import com.bibliotech.api.dto.LivreReadDTO;
import com.bibliotech.api.dto.LivreUpdateDTO;
import com.bibliotech.model.Livre;
import com.bibliotech.security.UtilisateurCourant;
import com.bibliotech.service.LivreService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;
import java.util.List;

/**
 * Ressource REST du catalogue. Aucune logique métier ici : HTTP + DTO + codes de retour.
 *  GET    /api/livres?q=&page=&size=   liste paginée + recherche      200          USER
 *  GET    /api/livres/{id}             détail                         200 / 404    USER
 *  POST   /api/livres                  création                       201 / 400    ADMIN
 *  PUT    /api/livres/{id}             mise à jour intégrale          200 / 404    ADMIN
 *  DELETE /api/livres/{id}             suppression                    204 / 409    ADMIN
 */
@Path("/livres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("USER")                       // par défaut : tout utilisateur connecté
public class LivreResource {

    @Inject
    LivreService service;

    /** Qui fait la requête (rempli par JaasAuthFilter). */
    @Context
    SecurityContext sec;

    @GET
    public Response list(@DefaultValue("")   @QueryParam("q")    String q,
                         @DefaultValue("0")  @QueryParam("page") int page,
                         @DefaultValue("20") @QueryParam("size") int size) {
        List<Livre> livres = q.isBlank()
                ? service.lister(page, size)
                : service.rechercher(q, page, size);
        return Response.ok(livres.stream().map(LivreReadDTO::from).toList()).build();
    }

    @GET
    @Path("/{id}")
    public LivreReadDTO get(@PathParam("id") long id) {
        return LivreReadDTO.from(service.chercher(id)
                .orElseThrow(() -> new NotFoundException("Livre introuvable : id=" + id)));
    }

    @POST
    @RolesAllowed("ADMIN")
    public Response create(@Valid @NotNull LivreCreateDTO dto, @Context UriInfo uri) {
        Livre cree = service.creer(dto.versEntite(), courant());
        URI location = uri.getAbsolutePathBuilder().path(String.valueOf(cree.getId())).build();
        return Response.created(location)                 // 201 Created + header Location
                       .entity(LivreReadDTO.from(cree))
                       .build();
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed("ADMIN")
    public LivreReadDTO update(@PathParam("id") long id, @Valid @NotNull LivreUpdateDTO dto) {
        return LivreReadDTO.from(service.modifier(id, dto.versEntite(), courant()));
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed("ADMIN")
    public Response delete(@PathParam("id") long id) {
        service.supprimer(id, courant());
        return Response.noContent().build();              // 204 No Content
    }

    private UtilisateurCourant courant() {
        return UtilisateurCourant.depuis(sec);
    }
}