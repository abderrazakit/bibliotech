package com.bibliotech.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bibliotech.model.Livre;
import com.bibliotech.support.BaseDeTestH2;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Exercice 7.2 : la pagination du catalogue (setFirstResult / setMaxResults). */
class LivrePaginationH2Test extends BaseDeTestH2 {

    private final LivreService service = new LivreService();

    @BeforeEach
    void vingtCinqLivres() {
        for (int i = 1; i <= 25; i++) {
            creerLivre("Livre " + i, "Auteur " + i, 1);
        }
    }

    @Test
    void vingt_cinq_livres_par_pages_de_10_donnent_10_10_5_puis_vide() {
        List<Livre> page0 = service.lister(0, 10);
        List<Livre> page1 = service.lister(1, 10);
        List<Livre> page2 = service.lister(2, 10);
        List<Livre> page3 = service.lister(3, 10);

        assertThat(page0).hasSize(10);
        assertThat(page1).hasSize(10);
        assertThat(page2).hasSize(5);
        assertThat(page3).isEmpty();

        // Aucun livre n'apparaît deux fois, aucun n'est oublié
        List<Long> ids = Stream.of(page0, page1, page2).flatMap(List::stream).map(Livre::getId).toList();
        assertThat(ids).hasSize(25).doesNotHaveDuplicates();
    }

    @Test
    void une_page_negative_est_traitee_comme_la_page_0() {
        assertThat(service.lister(-3, 10)).extracting(Livre::getId)
                .containsExactlyElementsOf(service.lister(0, 10).stream().map(Livre::getId).toList());
    }

    @Test
    void la_taille_de_page_est_bornee_entre_1_et_100() {
        assertThat(service.lister(0, 0)).hasSize(1);          // size=0 → 1
        assertThat(service.lister(0, -5)).hasSize(1);         // size négatif → 1
        assertThat(service.lister(0, 1_000_000)).hasSize(25); // size énorme → 100 max (ici 25 livres)
    }

    @Test
    void la_recherche_est_aussi_paginee() {
        // "Livre 1" correspond à Livre 1 et Livre 10 à 19 : 11 résultats
        assertThat(service.rechercher("Livre 1", 0, 5)).hasSize(5);
        assertThat(service.rechercher("Livre 1", 1, 5)).hasSize(5);
        assertThat(service.rechercher("Livre 1", 2, 5)).hasSize(1);
    }
}