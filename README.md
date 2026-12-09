# 🚌 EMPLOGO (Employee Go)

**EMPLOGO** est un projet universitaire de gestion du transport du personnel. Il consiste à développer une application desktop permettant de faciliter l'organisation et le suivi du transport des employés d'une entreprise.

L'application centralise les informations relatives aux employés, aux bus, aux chauffeurs, aux trajets, aux inscriptions et aux incidents, tout en facilitant le travail du responsable du transport.

## 🎯 Objectifs

- Simplifier la planification des trajets.
- Faciliter la gestion des employés, des bus et des chauffeurs.
- Organiser les inscriptions et le suivi des présences.
- Vérifier la disponibilité des ressources et respecter les règles de gestion.
- Assurer le suivi des incidents.
- Fournir des statistiques utiles au suivi du transport.

## ✨ Fonctionnalités principales

- **Gestion des employés :** ajout, modification, recherche et suppression, avec gestion de l'historique (désactivation d'un employé lié à d'autres données).
- **Gestion des bus :** suivi des informations, de la capacité et du statut des bus (disponible, en maintenance, hors service).
- **Gestion des chauffeurs :** gestion des informations, des permis et de la disponibilité (chaque chauffeur est un employé).
- **Gestion des trajets et des affectations :** création, modification et recherche des lignes de transport, puis affectation datée d'un bus et d'un chauffeur avec contrôle des conflits.
- **Gestion des inscriptions :** inscription des employés aux trajets, annulation et suivi des inscriptions.
- **Gestion des présences :** enregistrement de la présence de l'employé (présent, absent, en retard) depuis sa fiche d'inscription.
- **Gestion des incidents :** déclaration, consultation, modification et suivi des incidents (retard, panne, accident, comportement, autre).
- **Gestion des rôles :** profils Responsable, Administrateur et Chauffeur, avec un menu adapté à chaque profil.
- **Tableau de bord :** présentation d'indicateurs et d'informations sur l'activité du transport.

L'application intègre également des règles de gestion pour contrôler les affectations, les disponibilités et les contraintes liées aux ressources. Ces règles sont appliquées directement dans la base de données à l'aide de procédures de contrôle et de déclencheurs.

## 🚀 Technologies et outils utilisés

| Technologie | Utilisation |
|---|---|
| Java 17 | Langage de programmation |
| JavaFX 21 | Création des interfaces graphiques |
| Maven | Gestion du projet et des dépendances |
| MySQL / MariaDB | Stockage et gestion des données |
| JDBC (MySQL Connector/J) | Communication entre Java et MySQL |
| JUnit 5 | Réalisation des tests unitaires |
| Figma | Création des maquettes |
| UML | Modélisation du système |
| Git & GitHub | Gestion des versions et collaboration |

## 🏗️ Architecture du projet

Le projet adopte une architecture **MVC (Model – View – Controller)** associée à une couche DAO pour séparer l'interface graphique, la logique de coordination et l'accès aux données.

- **Model :** contient les classes représentant les entités métier et les énumérations (rôles, statuts, types d'incident).
- **View :** contient les interfaces JavaFX, les pages et les fenêtres de saisie de l'application.
- **Controller :** point d'entrée unique des vues vers les DAO (View → Controller → DAO). Il coordonne les actions de l'utilisateur et les opérations métier.
- **DAO :** assure les opérations d'accès à la base de données MySQL et traduit les erreurs SQL en messages lisibles.

Cette organisation permet de faciliter la maintenance, les tests et l'évolution de l'application.

**Organisation des trajets :**

Un « trajet » daté correspond à une ligne de la table `affectation` (ligne de transport + date + bus + chauffeur). La table `trajet` contient uniquement les lignes de transport (nom, lieu de départ, lieu d'arrivée).

## 📁 Structure du projet

```text
EMPLOGO/
│
├── pom.xml
├── .gitignore
├── db.properties
│
├── docs/
│   ├── Rapport_EMPLOGO.pdf
│   └── EMPLOGO_Guide.pdf
│
└── src/
    ├── main/
    │   ├── java/
    │   │   └── com/
    │   │       └── emplogo/
    │   │           ├── Main.java
    │   │           ├── Ctx.java
    │   │           ├── Page.java
    │   │           ├── Data.java
    │   │           │
    │   │           ├── controller/
    │   │           │   └── MainController.java
    │   │           │
    │   │           ├── dao/
    │   │           │   ├── dataBase.sql
    │   │           │   ├── DatabaseConnection.java
    │   │           │   ├── DaoException.java
    │   │           │   ├── Option.java
    │   │           │   ├── AffectationDAO.java
    │   │           │   ├── BusDAO.java
    │   │           │   ├── ChauffeurDAO.java
    │   │           │   ├── EmployeDAO.java
    │   │           │   ├── IncidentDAO.java
    │   │           │   ├── InscriptionDAO.java
    │   │           │   └── TrajetDAO.java
    │   │           │
    │   │           ├── model/
    │   │           │   ├── Utilisateur.java
    │   │           │   ├── Administrateur.java
    │   │           │   ├── ResponsableTransport.java
    │   │           │   ├── Chauffeur.java
    │   │           │   ├── Employe.java
    │   │           │   ├── Bus.java
    │   │           │   ├── Trajet.java
    │   │           │   ├── Arret.java
    │   │           │   ├── Affectation.java
    │   │           │   ├── Inscription.java
    │   │           │   ├── Incident.java
    │   │           │   ├── Rapport.java
    │   │           │   └── enums/
    │   │           │       ├── Role.java
    │   │           │       ├── StatutBus.java
    │   │           │       ├── StatutTrajet.java
    │   │           │       ├── StatutPresence.java
    │   │           │       └── TypeIncident.java
    │   │           │
    │   │           └── view/
    │   │               ├── AppShell.java
    │   │               ├── LoginView.java
    │   │               ├── DashboardPage.java
    │   │               ├── ListPages.java
    │   │               ├── AssignmentsPage.java
    │   │               ├── RegistrationsPage.java
    │   │               ├── AttendancePage.java
    │   │               ├── ReportsPage.java
    │   │               ├── RolesPage.java
    │   │               ├── PlanningPage.java
    │   │               ├── EmployeDialog.java
    │   │               ├── BusDialog.java
    │   │               ├── ChauffeurDialog.java
    │   │               ├── AffectationDialog.java
    │   │               ├── IncidentDialog.java
    │   │               ├── DeleteDialog.java
    │   │               ├── DialogKit.java
    │   │               └── Ui.java
    │   │
    │   └── resources/
    │       ├── styles.css
    │       ├── emplogo.png
    │       └── images/
    │           └── emplogo.png
    │
    └── test/
        └── java/
            └── com/
                └── emplogo/
                    ├── model/
                    ├── dao/
                    └── controller/
```

*Remarque : cette arborescence présente les principaux packages et fichiers de l'application. Elle n'est pas une liste exhaustive de toutes les classes.*

## 🎨 Maquettes Figma

Les maquettes de l'application sont disponibles sur Figma :

🔗 **Consulter les maquettes EMPLOGO**

## 👩‍💻 Équipe du projet

Projet réalisé par :

- **Imane KANOUNI**
- **Sara SERBOUT**
- **Bouchra ABLALLAH**
- **Aya EL HALLABI**
- **Najwa BOUKAFTANE**
- **Laila ELMAJDI**

**Encadrant :** Pr. Youssef ES-SAADY

**Établissement :** Faculté des Sciences Appliquées de Taroudant

**Formation :** Licence Génie Informatique – Semestre 5

**Année universitaire :** 2026/2027

---

## 🛠️ Installation et utilisation

EMPLOGO est une application desktop développée avec JavaFX et Maven, utilisant MySQL ou MariaDB comme système de gestion de base de données.

### Prérequis

- JDK 17 ou supérieur (JavaFX 21).
- Maven 3.9 ou supérieur.
- MySQL ou PhpMyAdmin ou MariaDB (par exemple via XAMPP), configuré sur `localhost:3306`.
- Un IDE Java (IntelliJ IDEA, Eclipse ou Visual Studio Code).

### 1. Récupérer le projet

```bash
git clone https://github.com/Imane1-star/EMPLOGO.git
cd EMPLOGO
```

### 2. Configurer la base de données

1. Démarrer le serveur MySQL ou MariaDB (par défaut sur `localhost:3306`).
2. Importer le script SQL `src/main/java/com/emplogo/dao/dataBase.sql`.

Ce script permet de créer la base de données `employgo`, qui contient 13 tables, des procédures de contrôle (`sp_verifier_*`), des déclencheurs et des données de test.

Avec le client MySQL :

```bash
mysql -u root < src/main/java/com/emplogo/dao/dataBase.sql
```

Il est également possible d'importer le fichier depuis **phpMyAdmin** ou **MySQL Workbench**, en utilisant leur fonctionnalité d'importation SQL.

3. Configurer les paramètres de connexion dans le fichier local `db.properties`, situé à la racine du projet. Ce fichier permet de définir l'URL JDBC, le nom d'utilisateur et le mot de passe selon la configuration de votre ordinateur.

**Important :** le fichier `db.properties` contient des paramètres locaux et ne doit pas être partagé sur GitHub. Il est exclu du suivi Git.

L'application n'utilise plus de compte MySQL `root` ni de mot de passe vide par défaut. Configurez un compte de base de données dédié à l'application, avec les droits nécessaires uniquement sur `employgo`.

Il est également possible de choisir une autre base de données au lancement, par exemple une base de test :

```bash
-Demplogo.db.url=jdbc:mysql://localhost:3306/employgo_test
```

Cette propriété permet de remplacer l'URL de connexion par défaut. Les paramètres de connexion sont gérés par `DatabaseConnection`.

### 3. Compiler et lancer l'application

Pour compiler le projet :

```bash
mvn compile
```

Pour exécuter les tests :

```bash
mvn clean test
```

Pour lancer l'application JavaFX :

```bash
mvn javafx:run
```

Au premier lancement sans administrateur actif, l'application demande de créer le premier compte administrateur. Les mots de passe sont stockés sous forme de hachages BCrypt; le rôle est chargé depuis la base de données et ne peut pas être choisi sur l'écran de connexion.

Pour une base existante contenant les comptes de démonstration, exécutez une seule fois `src/main/resources/db/migration/V2__reset_demo_account_passwords.sql`. Ce script désactive uniquement les comptes de démonstration répertoriés et invalide leurs mots de passe; il ne supprime pas les historiques associés. Après la connexion avec le nouvel administrateur, réinitialisez les mots de passe des comptes à conserver avant de les réactiver.

## 🧪 Tests

Le projet utilise **JUnit 5** pour vérifier le fonctionnement des classes métier, des DAO et du contrôleur principal.

Les tests automatisés sont organisés en trois groupes :

- **Model :** vérification du comportement des classes métier (employé, bus, trajet, inscription, etc.).
- **DAO :** vérification des opérations d'accès aux données, de la connexion à la base et de la gestion des erreurs.
- **Controller :** vérification du comportement du contrôleur principal et de la coordination des opérations.

Les tests permettent notamment de contrôler :

- Le comportement des classes métier.
- Les opérations CRUD (Create, Read, Update, Delete).
- Les opérations d'accès aux données de chaque DAO.
- La connexion à la base et la gestion des erreurs (`DatabaseConnection`, `DaoException`).
- Les règles de gestion et les contraintes métier.

Pour exécuter les tests automatisés :

```bash
mvn test
```

ou :

```bash
mvn clean test
```

### Vérifications d'intégration manuelles

Le projet contient également des vérifications manuelles d'intégration qui interagissent directement avec la base de données :

- `integration/CrudCheck` : vérification des opérations CRUD.
- `integration/DeleteCheck` : vérification des opérations de suppression et de conservation de l'historique.
- `integration/IncidentCheck` : vérification de la gestion des incidents.
- `integration/SmokeCheck` : ouverture des différentes pages de l'application (lecture seule).

**Important :** les vérifications qui modifient la base de données (`CrudCheck`, `DeleteCheck`, `IncidentCheck`) doivent être exécutées sur une copie de test, par exemple `employgo_test`, afin de ne pas altérer les données utilisées par l'application.

Exemple de préparation du classpath Maven :

```bash
mvn test-compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt
```

L'exécution d'une vérification manuelle peut ensuite être réalisée avec le classpath généré, en utilisant la classe correspondante et une URL JDBC pointant vers la base de test.

## ⚙️ Gestion des données et règles métier

L'application utilise des contraintes et des règles de gestion pour préserver la cohérence des données. Une partie de ces contrôles est réalisée directement dans MySQL à l'aide de procédures stockées `sp_verifier_*` et de déclencheurs.

Les messages d'erreur issus de ces contrôles sont pris en charge par l'application afin de fournir des informations compréhensibles à l'utilisateur.

Par exemple :

- Un bus indisponible, en maintenance planifiée ou en cours à la date du trajet ne peut pas être affecté à un trajet.
- Un chauffeur doit être actif et respecter les conditions de validité de son permis à la date du trajet.
- Les conflits d'affectation (bus ou chauffeur déjà affecté sur un créneau qui se chevauche) sont contrôlés.
- Les contrôles sur les inscriptions sont appliqués à la création et à la modification.
- Le statut d'un bus est synchronisé automatiquement avec ses maintenances.
- Les clés étrangères protègent les relations entre les différentes tables.
- Certaines suppressions sont remplacées par une désactivation ou une annulation afin de conserver l'historique : désactiver l'employé, suspendre le chauffeur, mettre le bus hors service, annuler le trajet ou l'inscription.
- Lorsque c'est possible, l'application propose également l'action « Supprimer tout », réalisée en une seule transaction.

## 🚧 État actuel du développement

Les fonctionnalités suivantes sont connectées à la base de données MySQL et permettent les opérations de gestion correspondantes :

- La gestion des employés, des bus et des chauffeurs.
- La gestion des trajets (lignes) et des affectations.
- La gestion des inscriptions et l'enregistrement des présences depuis les inscriptions.
- La gestion des incidents.

D'autres écrans utilisent encore des données de démonstration et nécessitent une intégration supplémentaire, notamment :

- La page de suivi des présences.
- Le planning du chauffeur.
- Certains indicateurs du tableau de bord.

Ces éléments seront progressivement améliorés au fur et à mesure de l'évolution du projet.

## 📚 Documentation

Le dossier `docs/` contient les documents relatifs au projet, notamment :

- Le rapport de conception et de réalisation (`Rapport_EMPLOGO.pdf`).
- Le guide d'utilisation de l'application (`EMPLOGO_Guide.pdf`).

---

**EMPLOGO – Employee Go**

*Une solution de gestion et d'organisation du transport du personnel.*


## Tests d'intégration MySQL

Les tests unitaires habituels ne nécessitent pas de serveur MySQL :

```bash
mvn test
```

Les tests d'intégration vérifient une vraie connexion MySQL, la présence des tables
de persistance, l'enregistrement/relecture d'une présence via `InscriptionDAO` et
l'insertion/relecture/suppression d'un incident via `IncidentDAO`.

Ils doivent être lancés sur une **base de test dédiée**, initialisée avec
`src/main/java/com/emplogo/dao/dataBase.sql`. Les tests de présence restaurent
l'état précédent. L'incident créé par le test est supprimé automatiquement.

Configurez les variables d'environnement avant l'exécution :

- `EMPLOGO_IT_DB_URL` : URL JDBC de la base de test (ex. `jdbc:mysql://localhost:3306/employgo_test?serverTimezone=UTC&characterEncoding=UTF-8`)
- `EMPLOGO_IT_DB_USER` : utilisateur MySQL
- `EMPLOGO_IT_DB_PASSWORD` : mot de passe MySQL (peut être vide)

Sous PowerShell :

```powershell
$env:EMPLOGO_IT_DB_URL = "jdbc:mysql://localhost:3306/employgo_test?serverTimezone=UTC&characterEncoding=UTF-8"
$env:EMPLOGO_IT_DB_USER = "root"
$env:EMPLOGO_IT_DB_PASSWORD = "votre_mot_de_passe"
mvn -Pintegration verify
```

Sous Linux/macOS :

```bash
export EMPLOGO_IT_DB_URL='jdbc:mysql://localhost:3306/employgo_test?serverTimezone=UTC&characterEncoding=UTF-8'
export EMPLOGO_IT_DB_USER='root'
export EMPLOGO_IT_DB_PASSWORD='votre_mot_de_passe'
mvn -Pintegration verify
```

Les tests qui manipulent une inscription ou une affectation sont ignorés si la
base ne contient pas encore de données correspondantes. N'exécutez pas ces tests
sur une base de production.

## Améliorations de l’interface (version notifications et recherche)

- Le menu de notifications présente les alertes sous forme de lignes cliquables : incidents à traiter, bus à vérifier et trajets sans inscription. Chaque alerte ouvre l’écran correspondant, si le compte possède l’autorisation nécessaire.
- Une pastille sur la cloche indique le nombre de catégories d’alertes accessibles. Le menu est actualisé à son ouverture.
- La recherche globale ou contextuelle est affichée uniquement sur les écrans où elle est reliée à une recherche effective. Elle est masquée sur les écrans sans fonction de recherche.
