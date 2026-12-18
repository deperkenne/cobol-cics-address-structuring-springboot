# CLAUDE.md — Structuration des adresses clients (COBOL / CICS / Spring Boot)

## But du projet

Une banque allemande garde les adresses de ses clients en texte libre : 3 lignes de 35 caractères dans un fichier VSAM du mainframe.
Les paiements au format ISO 20022 (pacs.008) exigent des adresses **structurées**, avec un champ pour chaque élément.
Ce projet transforme les anciennes adresses en adresses structurées. Il traite automatiquement les cas sûrs et envoie les cas douteux à un humain.

C'est un projet de portfolio : le code doit pouvoir être montré et expliqué en entretien.

## Chaîne de traitement

```
VSAM (anciennes adresses)
   │  lu par le programme COBOL ADRSEND sous CICS
   ▼
API HTTP CICS  ──  pages de 100 clients (paramètres from / count, champ "next")
   │  appelée par un client HTTP Spring Boot
   ▼
Spring Boot : découpage → score de confiance → tri
   │
   ├── score ≥ 80 → adresses-structurees.csv → chargé par un batch COBOL dans un NOUVEAU VSAM
   └── score < 80 → adresses-a-revoir.csv    → revu par un humain, puis rechargé
```

1. **Lecture :** Spring Boot appelle l'API CICS (`ADRSEND`) avec un client HTTP. Il lit les clients **par pages de 100** et suit la clé `next` jusqu'à la fin. Il ne lit jamais le VSAM directement.
2. **Traitement :** chaque adresse est découpée selon les règles métier ci-dessous, puis notée de 0 à 100.
3. **Stockage des adresses sûres :** les adresses avec un score ≥ 80 (statut AUTO) vont dans `adresses-structurees.csv`. Ce fichier est envoyé sur le mainframe, puis chargé par un batch COBOL dans un **nouveau VSAM KSDS** d'adresses structurées. La clé est l'identifiant client. L'ancien VSAM n'est jamais modifié.
4. **Stockage des adresses douteuses :** les adresses avec un score < 80 (statut REVISION) vont dans un **fichier séparé**, `adresses-a-revoir.csv`. Chaque ligne contient :
  - l'identifiant client ;
  - les 3 lignes d'origine ;
  - les champs proposés par le programme ;
  - le score ;
  - la liste des défauts trouvés.

   Le relecteur voit ainsi ce qu'il y avait, ce que le programme propose et pourquoi il doute. Une fois corrigées, ces lignes suivent le même chargement que le fichier AUTO.
   Les deux fichiers restent séparés pour qu'aucune adresse douteuse n'arrive dans le VSAM sans validation humaine.

## Besoins métier

### Champs à produire (ISO 20022, longueurs maximales de la norme)

| Champ | Contenu | Max |
|---|---|---|
| StrtNm | nom de la rue | 70 |
| BldgNb | numéro de la maison | 16 |
| PstBx | boîte postale (Postfach) | 16 |
| PstCd | code postal | 16 |
| TwnNm | ville (nom officiel) | 35 |
| Ctry | pays, code ISO à 2 lettres | 2 |
| c/o | « chez » (care of) | — |

### Pièges des adresses allemandes à gérer

- **Rue :** `Str.`, `Str`, `Strasse` et `Straße` donnent tous `Straße`. Exemples : `Goethestr.` → `Goethestraße`, `Bismarck Str.` → `Bismarck Straße`.
- **Numéro :** `12`, `12a`, `12 a` (→ `12a`), `12-14`, `7/1`.
- **c/o :** `c/o Firma Müller` va dans le champ c/o, pas dans la rue.
- **Boîte postale :** `Postfach 10 20 30` va dans PstBx. Une adresse avec boîte postale n'a pas besoin de numéro de maison.
- **Code postal :** 5 chiffres en Allemagne. Les préfixes `D-` et `DE-` sont retirés. Un code à 4 chiffres en Allemagne est un défaut, par exemple un zéro perdu (`4109 Leipzig`).
- **Ville :** on écrit le nom officiel (`Nürnberg`). `Nuernberg` est reconnu d'office. Une écriture sans tréma (`Nurnberg`) n'est acceptée que si elle figure dans `cities.csv` : c'est une décision métier.
- **Pays :** `DE`, `Deutschland`, `Germany` et `BRD` donnent `DE`. Une adresse étrangère (Autriche, Suisse…) va toujours en revue.
- **Désordre :** les lignes peuvent être dans n'importe quel ordre ou toutes sur une ligne séparée par des virgules. On reconnaît chaque morceau à sa forme, pas à sa position.
- **Casse :** une adresse tout en majuscules ou tout en minuscules est remise en casse normale (`GOETHESTR. 5` → `Goethestraße 5`).
- **Texte en trop :** `3. OG`, `Hinterhaus`… sont signalés, jamais devinés.
- **Encodage :** les données du mainframe sont en EBCDIC **IBM-1047** (ü = X'DC'). L'API les renvoie en UTF-8. Le CSV à recharger doit être reconverti en 1047 lors du transfert.

### Score de confiance

Score = 100 − somme des pénalités, jamais en dessous de 0. **AUTO si score ≥ 80**, sinon **REVISION**. Le seuil se règle dans `application.yml`.

| Défaut | Pénalité |
|---|---|
| Pays étranger | 50 |
| Code postal absent | 40 |
| Code postal invalide | 40 |
| Ville inconnue | 30 |
| Numéro absent (et pas de Postfach) | 25 |
| Texte non reconnu | 25 |
| Plusieurs candidats pour la rue | 15 |
| Ville écrite autrement que le nom officiel | 5 |

Règle d'or : **dans le doute, REVISION.** Une adresse fausse dans un paiement coûte plus cher qu'une relecture humaine.

## Contraintes de code

- **SOLID**, en particulier :
  - **responsabilité unique :** une classe fait une seule chose (découper, noter, lire, écrire, orchestrer) ;
  - **inversion des dépendances :** le domaine ne connaît ni HTTP, ni CICS, ni les fichiers. Il passe par des interfaces (`LegacyCustomerSource`, `ResultSink`, `CityDirectory`).
- **DRY :** chaque règle existe à un seul endroit. Les pénalités sont dans l'enum `Issue`, le seuil dans `application.yml`, les villes dans `cities.csv`.
- **Pas de code inutile, pas de code verbeux :** pas de classe, méthode ou option qui ne sert pas aujourd'hui. Pas de commentaire qui répète le code. Préférer les `record` Java.
- **Code court et qui a du sens :** si une méthode demande une explication longue, la simplifier.
- **Honnêteté :** ne jamais annoncer un résultat qui n'a pas été exécuté et ne pas présenter une limite comme résolue. Tout chiffre de précision doit dire sur quelles données il a été mesuré (le jeu généré n'est pas un jeu réel).
- **Tests :** chaque piège métier a son cas dans `AddressParserTest`. Toute nouvelle règle arrive avec son test.
- **Pile technique :** Java 21, Spring Boot 3, `RestClient`, JUnit 5. Côté mainframe : Enterprise COBOL, CICS TS, VSAM KSDS, JCL, Zowe CLI.

## Sécurité et dépôt GitHub

- Ne **jamais** committer `zowe.config.json` ni `zowe.config.user.json` : ils contiennent le mot de passe IBM Z Xplore.
- Retirer tout mot de passe de l'historique PowerShell ou des scripts avant de publier.
- Ne jamais écrire dans l'ancien VSAM : le résultat va dans un nouveau KSDS.
