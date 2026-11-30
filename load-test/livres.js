// Test de charge BiblioTech (étape 9.2) : 100 requêtes/s sur GET /api/livres pendant 30 s.
// Lancement :  k6 run -e PASSWORD=secret load-test/livres.js
// Le mot de passe est passé en paramètre : il n'est jamais écrit dans un fichier versionné.

import http from 'k6/http';
import { check, fail } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081/bibliotech';
const LOGIN = __ENV.LOGIN || 'alice';
const PASSWORD = __ENV.PASSWORD;

export const options = {
  scenarios: {
    catalogue: {
      executor: 'constant-arrival-rate', // débit FIXE, même si le serveur ralentit
      rate: 100,                         // 100 requêtes...
      timeUnit: '1s',                    // ... par seconde
      duration: '30s',                   // pendant 30 s → 3000 requêtes
      preAllocatedVUs: 20,               // "utilisateurs" prêts au départ
      maxVUs: 100,                       // k6 peut en ajouter si les réponses deviennent lentes
    },
  },
  // Objectifs : si l'un d'eux n'est pas atteint, k6 termine en échec
  thresholds: {
    http_req_failed: ['rate<0.01'],      // moins de 1 % d'erreurs
    http_req_duration: ['p(95)<500'],    // 95 % des réponses en moins de 500 ms
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

// Exécuté UNE fois avant le test : on se connecte et on partage le token
export function setup() {
  if (!PASSWORD) {
    fail('Mot de passe manquant : lancez  k6 run -e PASSWORD=... load-test/livres.js');
  }
  const res = http.post(`${BASE_URL}/api/login`,
      JSON.stringify({ login: LOGIN, password: PASSWORD }),
      { headers: { 'Content-Type': 'application/json' } });
  if (res.status !== 200) {
    fail(`Login impossible (HTTP ${res.status})`);
  }
  return { token: res.json('token') };
}

// Exécuté 100 fois par seconde
export default function (data) {
  const res = http.get(`${BASE_URL}/api/livres`, {
    headers: { Authorization: `Bearer ${data.token}` },
    tags: { name: 'GET /api/livres' },
  });
  const ok = check(res, {
    'statut 200': (r) => r.status === 200,
    'liste JSON': (r) => r.status === 200 && Array.isArray(r.json()),
  });

  // Diagnostic : pour chaque échec, le code, l'erreur réseau éventuelle, le requestId et le début du corps
  if (!ok) {
    console.warn(`ECHEC HTTP ${res.status} ${res.error || ''} `
               + `requestId=${res.headers['X-Request-Id'] || '-'} `
               + `duree=${Math.round(res.timings.duration)}ms `
               + `corps=${String(res.body).slice(0, 150)}`);
  }
}