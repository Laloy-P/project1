# Feuille de route

Ce que l'application pourrait faire ensuite, par ordre de priorité. Un élément reçoit un lien vers une issue GitHub seulement une fois qu'il est décidé de le construire : aucun ne l'est encore.

## Sélection libre pendant la revue

Pendant la revue, la personne dessine un cadre sur tout ce que l'application a manqué (un IBAN dont la faute de frappe tombe sur le code pays, un NIR à la clé erronée, un nom, une adresse) et ce cadre est caviardé comme n'importe quelle détection. C'est le filet de sécurité qui manque aujourd'hui : ce qui n'est pas détecté reste en clair.

## OCR des documents scannés

Les documents scannés, ou contenant une page presque sans texte, sont aujourd'hui refusés. Une reconnaissance de caractères permettrait de les accepter, à condition de savoir où se trouve chaque caractère reconnu pour le caviarder.

## Noms et adresses postales

Ils ne suivent aucun format vérifiable comme un IBAN ou un NIR : les repérer demande du traitement du langage. Ce sont pourtant les données personnelles les plus courantes d'un document.

## Traitement par lots

Déposer plusieurs documents d'un coup et les revoir à la suite, pour les organisations qui anonymisent des dossiers entiers plutôt qu'un fichier à la fois.

## Authentification

Indispensable avant tout déploiement public : aujourd'hui, toute personne qui atteint l'application voit l'historique des rapports et peut y déposer des documents.

## Déploiement Azure

Héberger l'application sur Azure (Container Apps pour l'API, Static Web Apps pour l'interface, PostgreSQL Flexible Server pour les rapports), une fois l'authentification en place.

## Valeurs coupées par un retour à la ligne ou un saut de page

Une valeur répartie sur deux lignes ou deux pages n'est pas détectée. Il faudrait recoller les lignes avant la détection, puis produire un cadre par morceau.

## Caviardage qui garde le reste du texte sélectionnable

Le document caviardé est fait d'images ([ADR 0002](https://github.com/Laloy-P/project1/blob/master/docs/adr/0002-redaction-removes-text.md)). Supprimer uniquement les caractères retenus dans le contenu de chaque page garderait le reste du texte copiable et le fichier plus léger, mais c'est complexe et fragile (polices, encodages, crénage).
