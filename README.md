# Caviardage RGPD

Une application web qui repère les données personnelles dans un PDF et produit une copie caviardée que l'on peut partager sans risque, avec un rapport de ce qui a été retiré.

![Démonstration : dépôt d'un bulletin de paie, revue des détections, caviardage, comparaison, téléchargement et historique](docs/demo.gif)

## Ce que fait l'application

Sous le RGPD, une organisation doit régulièrement transmettre une version anonymisée d'un document (bulletin de paie, RIB, contrat) à un sous-traitant, pour un audit ou comme jeu de test. Le raccourci habituel, dessiner des rectangles noirs dans un éditeur PDF, laisse le texte dans le fichier : il reste copiable et extractible. Ici, on dépose un PDF, l'application y trouve les données personnelles, on vérifie ses propositions, puis on télécharge une copie dont les valeurs ont réellement disparu. Seul un rapport est conservé, et il ne contient jamais une valeur complète.

- **Six types de données personnelles** : IBAN, NIR (numéro de sécurité sociale, Corse comprise), carte bancaire, SIRET, e-mail, téléphone français. IBAN, NIR, carte et SIRET sont vérifiés mathématiquement (mod-97, clé NIR, Luhn) : ces détections sont marquées « Validée ».
- **Revue interactive** : chaque page est affichée avec les détections encadrées d'une couleur par type, à côté d'une liste synchronisée ; un clic écarte un faux positif ou le restaure.
- **Caviardage qui retire vraiment le texte** : chaque page est rendue en image, les valeurs sont remplacées par un bandeau noir étiqueté (`[IBAN]`), et un PDF neuf est construit sans texte, métadonnées ni annotations de l'original ([ADR 0002](docs/adr/0002-redaction-removes-text.md)).
- **Comparaison** original / caviardé page par page, puis téléchargement de `<nom>_caviarde.pdf`.
- **Rien n'est gardé** : l'original et les fichiers dérivés sont supprimés après le téléchargement, ou après 30 minutes d'inactivité.
- **Historique en lecture seule** des rapports de caviardage, avec des valeurs partiellement masquées uniquement (`FR76 •••• •••• 1234`, [ADR 0001](docs/adr/0001-never-persist-full-personal-data.md)).

Toutes les étapes sont en français. Pile technique : Java 21, Spring Boot 3, Apache PDFBox 3, PostgreSQL, Angular, Docker Compose.

## Lancer l'application

Seul Docker est nécessaire (ni Java, ni Node, ni PostgreSQL à installer) :

```bash
docker compose up --build
```

Puis ouvrir http://localhost:8000 et déposer l'un des documents du dossier [`samples/`](samples/) :

| Fichier | Contenu | Détections attendues |
| --- | --- | --- |
| `bulletin_de_paie.pdf` | bulletin de paie d'une salariée | SIRET, NIR, IBAN, 3 e-mails, 2 téléphones |
| `rib.pdf` | relevé d'identité bancaire | IBAN, 2 e-mails, 2 téléphones |
| `contrat_de_travail.pdf` (2 pages) | CDI d'un salarié né à Ajaccio | SIRET, NIR corse (2A), carte Visa, 2 e-mails, 2 téléphones, et un IBAN mal saisi signalé « Non validée » ([ADR 0003](docs/adr/0003-iban-failing-check-is-still-detected.md)) |

Toutes les données de ces documents sont **fictives** : les identifiants sont calculés pour passer leurs contrôles sans appartenir à personne, les e-mails sont sur `exemple.fr` et les numéros de téléphone sont fictifs. Les noms et adresses ne sont pas détectés (voir les limites ci-dessous). Le script [`samples/generate.py`](samples/generate.py) (Python 3, sans dépendance) régénère les documents à l'identique.

Le port se change avec `FRONTEND_PORT=8100 docker compose up --build`.

## Lancer les tests

Les tests backend démarrent l'application et un vrai PostgreSQL via Testcontainers (Docker doit tourner) :

```bash
cd backend
./mvnw test
```

Le test de bout en bout (Playwright, Chromium) parcourt l'application démarrée par Docker Compose : dépôt de `samples/bulletin_de_paie.pdf`, un SIRET écarté, caviardage, comparaison, téléchargement, puis rapport en tête de l'historique. Deux tests plus courts vérifient la feuille de route : la page s'affiche sans appel à l'API, et le refus d'un document scanné y renvoie.

```bash
docker compose up -d --build
cd e2e
npm ci
npx playwright install --with-deps chromium   # --with-deps installe les bibliothèques système (sudo)
npx playwright test
```

Pour viser une autre adresse : `E2E_BASE_URL=http://localhost:8100 npx playwright test`.

## Comment ce projet a été construit

L'objectif était de montrer qu'un produit utile peut être livré vite avec un développement assisté par IA, sans sacrifier la rigueur. La démarche :

1. **Une spécification sous forme d'issue GitHub** ([#1](https://github.com/Laloy-P/project1/issues/1)) : problème, 43 user stories, décisions d'implémentation, contrat d'API, schéma, stratégie de test et hors-périmètre explicite.
2. **Des tickets en tranches verticales** (chaque ticket traverse PDF, API, interface et tests), avec leurs dépendances : [#2](https://github.com/Laloy-P/project1/issues/2) squelette (dépôt d'un PDF et affichage de ses pages) → [#3](https://github.com/Laloy-P/project1/issues/3) première détection de bout en bout (IBAN) → en parallèle [#4](https://github.com/Laloy-P/project1/issues/4) NIR, carte et SIRET, [#5](https://github.com/Laloy-P/project1/issues/5) e-mail et téléphone, [#6](https://github.com/Laloy-P/project1/issues/6) refus de dépôt, [#7](https://github.com/Laloy-P/project1/issues/7) revue interactive → [#8](https://github.com/Laloy-P/project1/issues/8) caviardage et comparaison → [#9](https://github.com/Laloy-P/project1/issues/9) suppression des fichiers, [#10](https://github.com/Laloy-P/project1/issues/10) historique → [#11](https://github.com/Laloy-P/project1/issues/11) démo, [#12](https://github.com/Laloy-P/project1/issues/12) feuille de route.
3. **Un glossaire** ([`GLOSSARY.md`](GLOSSARY.md)) qui fixe le vocabulaire du domaine (Détection, Détection validée, Revue, Caviardage, Rapport de caviardage, Valeur partiellement masquée) et que le code, l'API et les tests reprennent.
4. **Des décisions d'architecture (ADR)** pour ce qui serait coûteux à défaire :
   - [0001](docs/adr/0001-never-persist-full-personal-data.md) : ne jamais persister une valeur personnelle complète (documents en stockage temporaire, rapport avec valeurs partiellement masquées).
   - [0002](docs/adr/0002-redaction-removes-text.md) : le caviardage retire le texte au lieu de le recouvrir (rastérisation des pages).
   - [0003](docs/adr/0003-iban-failing-check-is-still-detected.md) : un IBAN qui échoue au contrôle mod-97 est tout de même signalé, car un IBAN mal saisi reste retrouvable.
5. **Des tests écrits d'abord, aux interfaces convenues** : l'API HTTP avec un vrai PostgreSQL (interface principale), le moteur de détection en tests tabulaires (une ligne de texte par cas limite), et un seul parcours Playwright de bout en bout. Les tests vérifient le comportement visible, par exemple que le texte extrait du document caviardé ne contient plus aucune valeur retenue et qu'aucune table de la base ne contient une valeur complète.
6. **Une méthode outillée** : les [skills d'ingénierie de Matt Pocock](https://github.com/mattpocock/skills) pour Claude Code cadrent chaque étape (spécification, découpage en tickets, glossaire et ADR, TDD, revue de code), pour que les agents suivent la même discipline qu'un développeur.
7. **Des agents IA (Claude Code) qui travaillent en parallèle**, chacun sur un ticket dans son propre git worktree, et **un humain qui relit chaque pull request dans le navigateur** et prend les décisions produit. L'ADR 0003 est né d'une question posée pendant la revue de [#3](https://github.com/Laloy-P/project1/issues/3) ([PR #16](https://github.com/Laloy-P/project1/pull/16)), puis a donné le ticket [#14](https://github.com/Laloy-P/project1/issues/14).

L'historique complet est visible dans les [issues](https://github.com/Laloy-P/project1/issues?q=is%3Aissue) et les [pull requests](https://github.com/Laloy-P/project1/pulls?q=is%3Apr).

## Limites connues

- **Ce que l'application ne détecte pas reste en clair** : par exemple un IBAN dont la faute de frappe tombe sur le code pays, ou les limites ci-dessous. La sélection libre (dessiner soi-même un cadre à caviarder pendant la revue) est le premier élément de la [feuille de route](ROADMAP.md).
- **Valeurs coupées par un retour à la ligne** (ou un saut de page) : elles ne sont pas détectées.
- **Le document caviardé n'a plus de texte sélectionnable** : ses pages sont des images (conséquence assumée de l'ADR 0002).
- **Documents scannés ou mixtes refusés** : toute page presque sans texte fait refuser le document, plutôt que de laisser passer des données non lues.
- **Carte bancaire, SIRET et NIR qui échouent à leur contrôle ne sont pas signalés** : faits uniquement de chiffres, ils produiraient trop de faux positifs (numéros de commande, de facture).
- **Adresses e-mail contenant des caractères non ASCII** (`josé@exemple.fr`) : non trouvées.
- **Noms et adresses postales** : non détectés (il faudrait du traitement du langage).
- **Aucune authentification** : l'application ne doit pas être déployée publiquement en l'état.
- **Les noms de fichiers originaux sont conservés dans les rapports** et peuvent eux-mêmes contenir des données personnelles (`bulletin_paie_jean_dupont.pdf`).

## Et ensuite ?

La feuille de route (OCR, ajout manuel de détections, noms et adresses, traitement par lots, authentification, déploiement Azure…) est dans [`ROADMAP.md`](ROADMAP.md) ([#12](https://github.com/Laloy-P/project1/issues/12)).
