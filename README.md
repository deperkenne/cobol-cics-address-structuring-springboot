# Structuration des adresses clients — Spring Boot / CICS

Lit les adresses libres de l'ancien VSAM via l'API HTTP CICS, les découpe en champs ISO 20022 (pacs.008),
les note de 0 à 100 et les trie : les cas sûrs dans un fichier AUTO, les cas douteux dans un fichier de
relecture humaine. Règles métier détaillées : [Claude.md](Claude.md).
Les programmes COBOL, JCL et définitions CICS vivent côté mainframe (Zowe Explorer), pas dans ce dépôt.

```
API CICS /customers ──RestClient, pages de 100──▶ découpage → score → tri
                                                   ├─ score ≥ 80 → out/adresses-structurees.csv
                                                   └─ score < 80 → out/adresses-a-revoir.csv
```

## Contenu

| Chemin | Rôle |
|---|---|
| `src/main/java/.../domain` | Découpage, score, orchestration ; aucune dépendance HTTP, CICS ou fichier |
| `src/main/java/.../infrastructure` | `CicsCustomerSource` (RestClient), `CsvResultSink`, `CsvCityDirectory` |
| `src/main/resources/application.yml` | Seuil AUTO, URL CICS, taille de page, dossier de sortie |
| `src/main/resources/cities.csv` | Villes connues et variantes acceptées (décision métier) |

## API CICS lue

`GET http://204.90.115.200:4590/customers?from=<id>&count=<n>`

```json
{"next":"C0000004","count":3,"customers":[
  {"id":"C0000001","name":"Max Fuchs","line1":"Burggasse 14","line2":"90402 Nürnberg","line3":" "}]}
```
`id`, `name`, `line1..3` deviennent `LegacyCustomer(cliId, cliNom, adrLigne1..3)` (CLI-ID, CLI-NOM, ADR-LIGNE(1..3)).
`from` absent = début du fichier ; la lecture suit `next` jusqu'à ce qu'il soit absent ou vide.

## Format des CSV

UTF-8, séparateur `;`, une ligne d'en-tête.

- AUTO : `customerId;StrtNm;BldgNb;PstBx;PstCd;TwnNm;Ctry;CareOf;score`
- REVISION : mêmes colonnes, puis `issues;line1;line2;line3` (défauts séparés par `|`, lignes d'origine entre guillemets).

Les 8 premières colonnes sont identiques dans les deux fichiers : un même batch de chargement peut lire l'un
ou l'autre. Les champs structurés ne contiennent jamais `;` ni `"` (un morceau avec `"` part en revue).
Le CSV doit être converti en IBM-1047 au transfert vers le mainframe (`zowe files upload ... --encoding IBM-1047`).

## Exécution (Java 21)

```powershell
./mvnw test
./mvnw spring-boot:run
```

## Résultats mesurés

Exécution contre l'API CICS ci-dessus le 17/12/2026 : 10 000 clients lus, **8 241 AUTO, 1 759 REVISION**.
Ce chiffre est une répartition, pas une précision : aucune adresse AUTO n'a été vérifiée à la main.

Défauts des adresses en REVISION : numéro absent 578, code postal absent 434, ville inconnue 386,
texte non reconnu 229, pays étranger 203, code postal invalide 178, écriture de ville 50.

## Limites connues

- `Oldenburg`, `Halle`, `Freiburg` et `Frankfurt` seuls ne sont pas dans `cities.csv` : plusieurs villes
  portent ces noms. Les ajouter comme variante est une décision métier.
- **Plusieurs candidats pour la rue** ne coûte que 15 points : `Wohnung 3, Goethestraße 5, 90402 Nürnberg`
  passe en AUTO (85). Le parseur propose le candidat qui ressemble à une rue ; relever la pénalité est à décider.
- Une rue sans numéro et sans suffixe reconnu (`Am Markt` seul) est classée « texte non reconnu ».
- La ville n'est pas contrôlée contre le code postal.
- Pas d'authentification sur l'appel HTTP CICS.
