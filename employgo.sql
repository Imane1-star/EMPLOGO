-- phpMyAdmin SQL Dump
-- version 5.2.3
-- https://www.phpmyadmin.net/
--
-- Host: 127.0.0.1
-- Generation Time: Dec 11, 2026 at 03:22 PM
-- Server version: 10.11.16-MariaDB
-- PHP Version: 8.5.12

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;

--
-- Database: `employgo`
--

DELIMITER $$
--
-- Procedures
--
CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_verifier_affectation` (IN `p_id_affectation` INT UNSIGNED, IN `p_id_bus` INT UNSIGNED, IN `p_id_chauffeur` INT UNSIGNED, IN `p_date_trajet` DATE, IN `p_heure_depart` TIME, IN `p_heure_arrivee` TIME)   BEGIN
 DECLARE v_statut_bus VARCHAR(20);
 DECLARE v_statut_chauffeur VARCHAR(20);
 DECLARE v_actif_employe TINYINT(1);
 DECLARE v_validite_permis DATE;
 -- Bus en maintenance ou hors service
 SELECT statut INTO v_statut_bus FROM bus WHERE id_bus = p_id_bus;
 IF v_statut_bus <> 'DISPONIBLE' THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Affectation refusée : le bus n''est pas DISPONIBLE (maintenance ou hors service).';
 END IF;
 -- Bus déjà pris sur un créneau qui se chevauche
 IF EXISTS (
 SELECT 1 FROM affectation a
 WHERE a.id_bus = p_id_bus
 AND a.date_trajet = p_date_trajet
 AND a.statut <> 'ANNULEE'
 AND a.id_affectation <> p_id_affectation
 AND a.heure_depart < p_heure_arrivee
 AND p_heure_depart < a.heure_arrivee
 ) THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Affectation refusée : ce bus est déjà affecté à un trajet qui se chevauche.';
 END IF;
 -- Bus en maintenance planifiée ou en cours à cette date
 IF EXISTS (
 SELECT 1 FROM maintenance m
 WHERE m.id_bus = p_id_bus
 AND m.statut IN ('PLANIFIEE','EN_COURS')
 AND p_date_trajet >= m.date_debut
 AND (m.date_fin IS NULL OR p_date_trajet <= m.date_fin)
 ) THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Affectation refusée : le bus est en maintenance (planifiée ou en cours) à cette date.';
 END IF;
-- Chauffeur : statut, employé actif, permis valide
 SELECT c.statut, e.actif, c.validite_permis
 INTO v_statut_chauffeur, v_actif_employe, v_validite_permis
 FROM chauffeur c
 JOIN employe e ON e.id_employe = c.id_employe
 WHERE c.id_chauffeur = p_id_chauffeur;
 IF v_statut_chauffeur <> 'ACTIF' THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Affectation refusée : le chauffeur n''est pas ACTIF.';
 END IF;
 IF v_actif_employe = 0 THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Affectation refusée : l''employé associé au chauffeur est désactivé.';
 END IF;
 IF v_validite_permis < p_date_trajet THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Affectation refusée : le permis du chauffeur est expiré à la date du trajet.';
 END IF;
 -- Chauffeur déjà pris sur un créneau qui se chevauche
 IF EXISTS (
 SELECT 1 FROM affectation a
 WHERE a.id_chauffeur = p_id_chauffeur
 AND a.date_trajet = p_date_trajet
 AND a.statut <> 'ANNULEE'
 AND a.id_affectation <> p_id_affectation
 AND a.heure_depart < p_heure_arrivee
 AND p_heure_depart < a.heure_arrivee
 ) THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Affectation refusée : ce chauffeur conduit déjà un trajet qui se chevauche.';
 END IF;
END$$

CREATE DEFINER=`root`@`localhost` PROCEDURE `sp_verifier_inscription` (IN `p_id_inscription` INT UNSIGNED, IN `p_id_employe` INT UNSIGNED, IN `p_id_affectation` INT UNSIGNED)   BEGIN
 DECLARE v_actif TINYINT(1);
 DECLARE v_id_trajet INT UNSIGNED;
 DECLARE v_date_trajet DATE;
 DECLARE v_capacite SMALLINT UNSIGNED;
 DECLARE v_nb_inscrits INT;
 -- Employé désactivé
 SELECT actif INTO v_actif FROM employe WHERE id_employe = p_id_employe;
 IF v_actif = 0 THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Inscription refusée : l''employé est désactivé.';
 END IF;
 -- Infos de l'affectation et capacité du bus (ligne verrouillée)
 SELECT a.id_trajet, a.date_trajet, b.capacite
 INTO v_id_trajet, v_date_trajet, v_capacite
 FROM affectation a
 JOIN bus b ON b.id_bus = a.id_bus
 WHERE a.id_affectation = p_id_affectation
 FOR UPDATE;
 -- Capacité du bus
 SELECT COUNT(*) INTO v_nb_inscrits
 FROM inscription
 WHERE id_affectation = p_id_affectation
 AND statut = 'CONFIRMEE'
 AND id_inscription <> p_id_inscription;
 IF v_nb_inscrits >= v_capacite THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Inscription refusée : la capacité du bus est atteinte.';
 END IF;
 -- Même employé, même trajet, même date
 IF EXISTS (
 SELECT 1
 FROM inscription i
 JOIN affectation a ON a.id_affectation = i.id_affectation
 WHERE i.id_employe = p_id_employe
 AND i.statut = 'CONFIRMEE'
 AND i.id_inscription <> p_id_inscription
 AND a.statut <> 'ANNULEE'
 AND a.id_trajet = v_id_trajet
 AND a.date_trajet = v_date_trajet
 ) THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Inscription refusée : cet employé est déjà inscrit à ce trajet à cette date.';
 END IF;
 END$$

DELIMITER ;

-- --------------------------------------------------------

--
-- Table structure for table `affectation`
--

CREATE TABLE `affectation` (
  `id_affectation` int(10) UNSIGNED NOT NULL,
  `id_trajet` int(10) UNSIGNED NOT NULL,
  `id_bus` int(10) UNSIGNED NOT NULL,
  `id_chauffeur` int(10) UNSIGNED NOT NULL,
  `date_trajet` date NOT NULL,
  `heure_depart` time NOT NULL,
  `heure_arrivee` time NOT NULL,
  `statut` enum('PLANIFIEE','EN_COURS','TERMINEE','ANNULEE') NOT NULL DEFAULT 'PLANIFIEE'
) ;

--
-- Dumping data for table `affectation`
--

INSERT INTO `affectation` (`id_affectation`, `id_trajet`, `id_bus`, `id_chauffeur`, `date_trajet`, `heure_depart`, `heure_arrivee`, `statut`) VALUES
(1, 1, 1, 1, '2026-11-05', '07:00:00', '08:00:00', 'TERMINEE'),
(2, 2, 2, 2, '2026-11-05', '07:15:00', '08:15:00', 'TERMINEE'),
(3, 3, 3, 3, '2026-11-05', '07:30:00', '08:30:00', 'TERMINEE'),
(4, 5, 1, 1, '2026-11-05', '17:00:00', '18:00:00', 'TERMINEE'),
(5, 5, 2, 2, '2026-11-05', '17:15:00', '18:15:00', 'TERMINEE'),
(6, 1, 1, 1, '2026-11-06', '07:00:00', '08:00:00', 'TERMINEE'),
(7, 2, 2, 2, '2026-11-06', '07:15:00', '08:15:00', 'TERMINEE'),
(8, 3, 3, 3, '2026-11-06', '07:30:00', '08:30:00', 'TERMINEE'),
(9, 5, 1, 1, '2026-11-06', '17:00:00', '18:00:00', 'TERMINEE'),
(10, 5, 2, 2, '2026-11-06', '17:15:00', '18:15:00', 'TERMINEE'),
(11, 1, 1, 1, '2026-11-09', '07:00:00', '08:00:00', 'PLANIFIEE'),
(12, 2, 2, 2, '2026-11-09', '07:15:00', '08:15:00', 'PLANIFIEE'),
(13, 3, 3, 3, '2026-11-09', '07:30:00', '08:30:00', 'PLANIFIEE'),
(14, 5, 1, 1, '2026-11-09', '17:00:00', '18:00:00', 'PLANIFIEE'),
(15, 5, 2, 2, '2026-11-09', '17:15:00', '18:15:00', 'PLANIFIEE'),
(16, 1, 1, 1, '2026-11-10', '07:00:00', '08:00:00', 'PLANIFIEE'),
(17, 2, 2, 2, '2026-11-10', '07:15:00', '08:15:00', 'PLANIFIEE'),
(18, 3, 3, 3, '2026-11-10', '07:30:00', '08:30:00', 'PLANIFIEE'),
(19, 5, 1, 1, '2026-11-10', '17:00:00', '18:00:00', 'PLANIFIEE'),
(20, 5, 2, 2, '2026-11-10', '17:15:00', '18:15:00', 'PLANIFIEE'),
(21, 4, 4, 3, '2026-11-10', '07:30:00', '08:30:00', 'ANNULEE'),
(22, 1, 1, 1, '2026-12-20', '08:00:00', '10:00:00', 'PLANIFIEE'),
(23, 1, 1, 1, '2027-06-15', '08:00:00', '10:00:00', 'PLANIFIEE'),
(24, 1, 1, 1, '2028-06-15', '08:00:00', '10:00:00', 'PLANIFIEE');

--
-- Triggers `affectation`
--
DELIMITER $$
CREATE TRIGGER `trg_affectation_bi` BEFORE INSERT ON `affectation` FOR EACH ROW BEGIN
 IF NEW.statut <> 'ANNULEE' THEN
 CALL sp_verifier_affectation(0, NEW.id_bus, NEW.id_chauffeur,
 NEW.date_trajet, NEW.heure_depart, NEW.heure_arrivee);
 END IF;
END
$$
DELIMITER ;
DELIMITER $$
CREATE TRIGGER `trg_affectation_bu` BEFORE UPDATE ON `affectation` FOR EACH ROW BEGIN
 DECLARE v_capacite SMALLINT UNSIGNED;
 DECLARE v_nb_inscrits INT;
 IF NEW.statut <> 'ANNULEE' THEN
 IF OLD.statut = 'ANNULEE'
 OR NEW.id_bus <> OLD.id_bus
 OR NEW.id_chauffeur <> OLD.id_chauffeur
 OR NEW.date_trajet <> OLD.date_trajet
 OR NEW.heure_depart <> OLD.heure_depart
 OR NEW.heure_arrivee <> OLD.heure_arrivee THEN
 CALL sp_verifier_affectation(OLD.id_affectation, NEW.id_bus, NEW.id_chauffeur,
 NEW.date_trajet, NEW.heure_depart, NEW.heure_arrivee);
 END IF;
 -- Changement de bus : le nouveau bus doit pouvoir accueillir les inscrits
 IF NEW.id_bus <> OLD.id_bus THEN
 SELECT capacite INTO v_capacite FROM bus WHERE id_bus = NEW.id_bus;
 SELECT COUNT(*) INTO v_nb_inscrits
 FROM inscription
 WHERE id_affectation = OLD.id_affectation AND statut = 'CONFIRMEE';
 IF v_nb_inscrits > v_capacite THEN
 SIGNAL SQLSTATE '45000'
 SET MESSAGE_TEXT = 'Changement de bus refusé : la capacité du nouveau bus est inférieure au nombre d''inscrits.';
 END IF;
 END IF;
 END IF;
END
$$
DELIMITER ;

-- --------------------------------------------------------

--
-- Table structure for table `bus`
--

CREATE TABLE `bus` (
  `id_bus` int(10) UNSIGNED NOT NULL,
  `immatriculation` varchar(20) NOT NULL,
  `marque` varchar(50) DEFAULT NULL,
  `modele` varchar(50) DEFAULT NULL,
  `capacite` smallint(5) UNSIGNED NOT NULL,
  `statut` enum('DISPONIBLE','EN_MAINTENANCE','HORS_SERVICE') NOT NULL DEFAULT 'DISPONIBLE'
) ;

--
-- Dumping data for table `bus`
--

INSERT INTO `bus` (`id_bus`, `immatriculation`, `marque`, `modele`, `capacite`, `statut`) VALUES
(1, 'AB-123-CD', 'Mercedes-Benz', 'Tourismo', 50, 'EN_MAINTENANCE'),
(2, 'EF-456-GH', 'Iveco', 'Crossway', 45, 'DISPONIBLE'),
(3, 'IJ-789-KL', 'Renault', 'Master minibus', 20, 'DISPONIBLE'),
(4, 'MN-012-OP', 'Mercedes-Benz', 'Sprinter', 18, 'DISPONIBLE'),
(5, 'QR-345-ST', 'Volvo', '9700', 55, 'DISPONIBLE'),
(6, 'UV-678-WX', 'Setra', 'S 315 HD', 49, 'HORS_SERVICE');

-- --------------------------------------------------------

--
-- Table structure for table `chauffeur`
--

CREATE TABLE `chauffeur` (
  `id_chauffeur` int(10) UNSIGNED NOT NULL,
  `id_employe` int(10) UNSIGNED NOT NULL,
  `numero_permis` varchar(30) NOT NULL,
  `validite_permis` date NOT NULL,
  `statut` enum('ACTIF','EN_CONGE','SUSPENDU') NOT NULL DEFAULT 'ACTIF'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `chauffeur`
--

INSERT INTO `chauffeur` (`id_chauffeur`, `id_employe`, `numero_permis`, `validite_permis`, `statut`) VALUES
(1, 3, 'PERM-2019-0345', '2029-03-14', 'ACTIF'),
(2, 4, 'PERM-2016-1187', '2028-09-30', 'ACTIF'),
(3, 5, 'PERM-2020-2260', '2030-01-20', 'ACTIF'),
(4, 6, 'PERM-2014-0921', '2028-05-10', 'EN_CONGE'),
(5, 16, 'PERM-2013-0457', '2025-06-30', 'SUSPENDU');

-- --------------------------------------------------------

--
-- Table structure for table `compte_utilisateur`
--

CREATE TABLE `compte_utilisateur` (
  `id_compte` int(10) UNSIGNED NOT NULL,
  `login` varchar(60) NOT NULL,
  `mot_de_passe_hash` varchar(255) NOT NULL,
  `actif` tinyint(1) NOT NULL DEFAULT 1,
  `derniere_connexion` datetime DEFAULT NULL,
  `id_role` int(10) UNSIGNED NOT NULL,
  `id_employe` int(10) UNSIGNED DEFAULT NULL
) ;

--
-- Dumping data for table `compte_utilisateur`
--

INSERT INTO `compte_utilisateur` (`id_compte`, `login`, `mot_de_passe_hash`, `actif`, `derniere_connexion`, `id_role`, `id_employe`) VALUES
(1, 'karim.benali', '$2a$10$PLACEHOLDERplaceholderPLACEHOLDERplaceholderPLACEHOLDERplac', 1, '2026-11-06 08:11:00', 1, 1),
(2, 'sophie.martin', '$2a$12$AbG3TQ2zxOsQxELLA8ZwKe7rjSLd0zAhVVhJ2MDB0XPUBNVMjlI.6', 1, '2026-12-11 11:21:33', 2, 2),
(3, 'youssef.haddad', '$2a$12$AbG3TQ2zxOsQxELLA8ZwKe7rjSLd0zAhVVhJ2MDB0XPUBNVMjlI.6', 1, '2026-12-11 11:21:48', 3, 3),
(4, 'marc.dubois', '$2a$10$PLACEHOLDERplaceholderPLACEHOLDERplaceholderPLACEHOLDERplac', 1, '2026-11-06 08:14:00', 3, 4),
(5, 'amina.berrada', '$2a$12$AbG3TQ2zxOsQxELLA8ZwKe7rjSLd0zAhVVhJ2MDB0XPUBNVMjlI.6', 1, '2026-12-11 11:22:05', 4, 7),
(6, 'julien.moreau', '$2a$10$PLACEHOLDERplaceholderPLACEHOLDERplaceholderPLACEHOLDERplac', 1, NULL, 4, 8),
(7, 'admin.technique', '$2a$12$AbG3TQ2zxOsQxELLA8ZwKe7rjSLd0zAhVVhJ2MDB0XPUBNVMjlI.6', 1, '2026-12-11 14:48:54', 1, NULL);

-- --------------------------------------------------------

--
-- Table structure for table `employe`
--

CREATE TABLE `employe` (
  `id_employe` int(10) UNSIGNED NOT NULL,
  `matricule` varchar(20) NOT NULL,
  `nom` varchar(60) NOT NULL,
  `prenom` varchar(60) NOT NULL,
  `email` varchar(120) NOT NULL,
  `telephone` varchar(20) DEFAULT NULL,
  `adresse` varchar(255) DEFAULT NULL,
  `departement` varchar(80) DEFAULT NULL,
  `date_embauche` date DEFAULT NULL,
  `actif` tinyint(1) NOT NULL DEFAULT 1
) ;

--
-- Dumping data for table `employe`
--

INSERT INTO `employe` (`id_employe`, `matricule`, `nom`, `prenom`, `email`, `telephone`, `adresse`, `departement`, `date_embauche`, `actif`) VALUES
(1, 'EMP001', 'Benali', 'Karim', 'karim.benali@employgo.test', '0600000001', '12 rue des Acacias', 'Direction', '2015-03-02', 1),
(2, 'EMP002', 'Martin', 'Sophie', 'sophie.martin@employgo.test', '0600000002', '8 avenue de la Gare', 'Ressources humaines', '2017-09-11', 1),
(3, 'EMP003', 'Haddad', 'Youssef', 'youssef.haddad@employgo.test', '0600000003', '27 boulevard du Port', 'Transport', '2018-01-15', 1),
(4, 'EMP004', 'Dubois', 'Marc', 'marc.dubois@employgo.test', '0600000004', '3 impasse des Lilas', 'Transport', '2016-06-20', 1),
(5, 'EMP005', 'El Idrissi', 'Nadia', 'nadia.elidrissi@employgo.test', '0600000005', '45 rue Victor Hugo', 'Transport', '2019-04-08', 1),
(6, 'EMP006', 'Lambert', 'Pierre', 'pierre.lambert@employgo.test', '0600000006', '16 rue du Marché', 'Transport', '2014-11-03', 1),
(7, 'EMP007', 'Berrada', 'Amina', 'amina.berrada@employgo.test', '0600000007', '21 résidence Les Orangers', 'Comptabilité', '2020-02-17', 1),
(8, 'EMP008', 'Moreau', 'Julien', 'julien.moreau@employgo.test', '0600000008', '9 rue des Écoles', 'Informatique', '2021-05-03', 1),
(9, 'EMP009', 'Cherkaoui', 'Salma', 'salma.cherkaoui@employgo.test', '0600000009', '34 avenue Mohammed V', 'Production', '2019-10-14', 1),
(10, 'EMP010', 'Leroy', 'Thomas', 'thomas.leroy@employgo.test', '0600000010', '5 allée des Pins', 'Logistique', '2022-01-10', 1),
(11, 'EMP011', 'Benjelloun', 'Lina', 'lina.benjelloun@employgo.test', '0600000011', '18 rue de la Paix', 'Qualité', '2020-09-01', 1),
(12, 'EMP012', 'Tazi', 'Omar', 'omar.tazi@employgo.test', '0600000012', '62 rue du Stade', 'Production', '2018-07-23', 1),
(13, 'EMP013', 'Petit', 'Camille', 'camille.petit@employgo.test', '0600000013', '11 chemin des Vignes', 'Commercial', '2023-03-06', 1),
(14, 'EMP014', 'Idrissi', 'Hassan', 'hassan.idrissi@employgo.test', '0600000014', '7 rue des Oliviers', 'Production', '2017-02-13', 0),
(15, 'EMP015', 'Fontaine', 'Léa', 'lea.fontaine@employgo.test', '0600000015', '29 rue Pasteur', 'Maintenance', '2021-11-22', 1),
(16, 'EMP016', 'Rachidi', 'Mehdi', 'mehdi.rachidi@employgo.test', '0600000016', '14 rue des Jardins', 'Transport', '2013-05-27', 1),
(107, 'AB123456', 'Amrani', 'Yassine', 'yassine.amrani@example.com', '0600000000', NULL, NULL, NULL, 1);

-- --------------------------------------------------------

--
-- Table structure for table `incident`
--

CREATE TABLE `incident` (
  `id_incident` int(10) UNSIGNED NOT NULL,
  `id_affectation` int(10) UNSIGNED NOT NULL,
  `id_compte` int(10) UNSIGNED DEFAULT NULL,
  `type` enum('PANNE','ACCIDENT','RETARD','COMPORTEMENT','AUTRE') NOT NULL,
  `gravite` enum('MINEURE','MODEREE','GRAVE','CRITIQUE') NOT NULL,
  `description` text DEFAULT NULL,
  `date_incident` datetime NOT NULL,
  `statut` enum('OUVERT','EN_COURS','RESOLU','CLOTURE') NOT NULL DEFAULT 'OUVERT',
  `mode_declaration` enum('APPLICATION','TELEPHONE','RAPPORT_PAPIER','SIGNALEMENT_CHAUFFEUR') NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `incident`
--

INSERT INTO `incident` (`id_incident`, `id_affectation`, `id_compte`, `type`, `gravite`, `description`, `date_incident`, `statut`, `mode_declaration`) VALUES
(1, 1, 5, 'RETARD', 'MINEURE', 'Retard d\'environ 10 minutes dû à la circulation.', '2026-11-05 07:40:00', 'RESOLU', 'APPLICATION'),
(2, 3, NULL, 'PANNE', 'MODEREE', 'Voyant moteur allumé, vérification demandée à l\'atelier.', '2026-11-05 07:55:00', 'RESOLU', 'TELEPHONE'),
(3, 7, 3, 'COMPORTEMENT', 'MINEURE', 'Passager bruyant, rappel des règles effectué par le chauffeur.', '2026-11-06 07:30:00', 'OUVERT', 'APPLICATION'),
(4, 9, NULL, 'AUTRE', 'MINEURE', 'Siège endommagé signalé sur formulaire papier.', '2026-11-06 17:20:00', 'OUVERT', 'RAPPORT_PAPIER'),
(5, 8, 2, 'ACCIDENT', 'GRAVE', 'Accrochage léger au rond-point, constat amiable établi.', '2026-11-06 08:05:00', 'OUVERT', 'APPLICATION');

-- --------------------------------------------------------

--
-- Table structure for table `inscription`
--

CREATE TABLE `inscription` (
  `id_inscription` int(10) UNSIGNED NOT NULL,
  `id_employe` int(10) UNSIGNED NOT NULL,
  `id_affectation` int(10) UNSIGNED NOT NULL,
  `date_inscription` datetime NOT NULL DEFAULT current_timestamp(),
  `statut` enum('CONFIRMEE','ANNULEE') NOT NULL DEFAULT 'CONFIRMEE'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `inscription`
--

INSERT INTO `inscription` (`id_inscription`, `id_employe`, `id_affectation`, `date_inscription`, `statut`) VALUES
(1, 7, 1, '2026-11-03 08:03:00', 'CONFIRMEE'),
(2, 8, 1, '2026-11-03 08:06:00', 'CONFIRMEE'),
(3, 9, 1, '2026-11-03 08:09:00', 'CONFIRMEE'),
(4, 14, 1, '2026-11-03 08:12:00', 'CONFIRMEE'),
(5, 10, 2, '2026-11-03 08:15:00', 'CONFIRMEE'),
(6, 11, 2, '2026-11-03 08:18:00', 'CONFIRMEE'),
(7, 15, 2, '2026-11-03 08:21:00', 'CONFIRMEE'),
(8, 12, 3, '2026-11-03 08:24:00', 'CONFIRMEE'),
(9, 13, 3, '2026-11-03 08:27:00', 'CONFIRMEE'),
(10, 7, 4, '2026-11-03 08:30:00', 'CONFIRMEE'),
(11, 8, 4, '2026-11-03 08:33:00', 'CONFIRMEE'),
(12, 10, 4, '2026-11-03 08:36:00', 'CONFIRMEE'),
(13, 13, 4, '2026-11-03 08:39:00', 'ANNULEE'),
(14, 15, 4, '2026-11-03 08:42:00', 'CONFIRMEE'),
(15, 9, 5, '2026-11-03 08:45:00', 'CONFIRMEE'),
(16, 11, 5, '2026-11-03 08:48:00', 'CONFIRMEE'),
(17, 12, 5, '2026-11-03 08:51:00', 'CONFIRMEE'),
(18, 7, 6, '2026-11-04 08:54:00', 'CONFIRMEE'),
(19, 8, 6, '2026-11-04 08:57:00', 'CONFIRMEE'),
(20, 9, 6, '2026-11-04 08:00:00', 'CONFIRMEE'),
(21, 14, 6, '2026-11-04 08:03:00', 'CONFIRMEE'),
(22, 10, 7, '2026-11-04 08:06:00', 'CONFIRMEE'),
(23, 11, 7, '2026-11-04 08:09:00', 'CONFIRMEE'),
(24, 15, 7, '2026-11-04 08:12:00', 'CONFIRMEE'),
(25, 12, 8, '2026-11-04 08:15:00', 'CONFIRMEE'),
(26, 13, 8, '2026-11-04 08:18:00', 'CONFIRMEE'),
(27, 7, 9, '2026-11-04 08:21:00', 'CONFIRMEE'),
(28, 8, 9, '2026-11-04 08:24:00', 'CONFIRMEE'),
(29, 10, 9, '2026-11-04 08:27:00', 'CONFIRMEE'),
(30, 13, 9, '2026-11-04 08:30:00', 'CONFIRMEE'),
(31, 15, 9, '2026-11-04 08:33:00', 'CONFIRMEE'),
(32, 9, 10, '2026-11-04 08:36:00', 'CONFIRMEE'),
(33, 11, 10, '2026-11-04 08:39:00', 'CONFIRMEE'),
(34, 12, 10, '2026-11-04 08:42:00', 'CONFIRMEE'),
(35, 7, 11, '2026-11-07 08:45:00', 'CONFIRMEE'),
(36, 8, 11, '2026-11-07 08:48:00', 'CONFIRMEE'),
(37, 9, 11, '2026-11-07 08:51:00', 'CONFIRMEE'),
(38, 10, 12, '2026-11-07 08:54:00', 'CONFIRMEE'),
(39, 11, 12, '2026-11-07 08:57:00', 'CONFIRMEE'),
(40, 15, 12, '2026-11-07 08:00:00', 'ANNULEE'),
(41, 12, 13, '2026-11-07 08:03:00', 'CONFIRMEE'),
(42, 13, 13, '2026-11-07 08:06:00', 'CONFIRMEE'),
(43, 7, 14, '2026-11-07 08:09:00', 'CONFIRMEE'),
(44, 8, 14, '2026-11-07 08:12:00', 'CONFIRMEE'),
(45, 10, 14, '2026-11-07 08:15:00', 'CONFIRMEE'),
(46, 13, 14, '2026-11-07 08:18:00', 'CONFIRMEE'),
(47, 15, 14, '2026-11-07 08:21:00', 'CONFIRMEE'),
(48, 9, 15, '2026-11-07 08:24:00', 'CONFIRMEE'),
(49, 11, 15, '2026-11-07 08:27:00', 'CONFIRMEE'),
(50, 12, 15, '2026-11-07 08:30:00', 'CONFIRMEE'),
(51, 7, 16, '2026-11-08 08:33:00', 'CONFIRMEE'),
(52, 8, 16, '2026-11-08 08:36:00', 'CONFIRMEE'),
(53, 9, 16, '2026-11-08 08:39:00', 'CONFIRMEE'),
(54, 10, 17, '2026-11-08 08:42:00', 'CONFIRMEE'),
(55, 11, 17, '2026-11-08 08:45:00', 'CONFIRMEE'),
(56, 15, 17, '2026-11-08 08:48:00', 'CONFIRMEE'),
(57, 12, 18, '2026-11-08 08:51:00', 'CONFIRMEE'),
(58, 13, 18, '2026-11-08 08:54:00', 'CONFIRMEE'),
(59, 7, 19, '2026-11-08 08:57:00', 'CONFIRMEE'),
(60, 8, 19, '2026-11-08 08:00:00', 'CONFIRMEE'),
(61, 10, 19, '2026-11-08 08:03:00', 'CONFIRMEE'),
(62, 13, 19, '2026-11-08 08:06:00', 'CONFIRMEE'),
(63, 15, 19, '2026-11-08 08:09:00', 'CONFIRMEE'),
(64, 9, 20, '2026-11-08 08:12:00', 'CONFIRMEE'),
(65, 11, 20, '2026-11-08 08:15:00', 'CONFIRMEE'),
(66, 12, 20, '2026-11-08 08:18:00', 'CONFIRMEE');

--
-- Triggers `inscription`
--
DELIMITER $$
CREATE TRIGGER `trg_inscription_bi` BEFORE INSERT ON `inscription` FOR EACH ROW BEGIN
 IF NEW.statut = 'CONFIRMEE' THEN
 CALL sp_verifier_inscription(0, NEW.id_employe, NEW.id_affectation);
 END IF;
END
$$
DELIMITER ;
DELIMITER $$
CREATE TRIGGER `trg_inscription_bu` BEFORE UPDATE ON `inscription` FOR EACH ROW BEGIN
 IF NEW.statut = 'CONFIRMEE'
 AND (OLD.statut <> 'CONFIRMEE'
 OR NEW.id_employe <> OLD.id_employe
 OR NEW.id_affectation <> OLD.id_affectation) THEN
 CALL sp_verifier_inscription(OLD.id_inscription, NEW.id_employe, NEW.id_affectation);
 END IF;
END
$$
DELIMITER ;

-- --------------------------------------------------------

--
-- Table structure for table `maintenance`
--

CREATE TABLE `maintenance` (
  `id_maintenance` int(10) UNSIGNED NOT NULL,
  `id_bus` int(10) UNSIGNED NOT NULL,
  `type` enum('PREVENTIVE','CORRECTIVE') NOT NULL,
  `date_debut` date NOT NULL,
  `date_fin` date DEFAULT NULL,
  `statut` enum('PLANIFIEE','EN_COURS','TERMINEE','ANNULEE') NOT NULL
) ;

--
-- Dumping data for table `maintenance`
--

INSERT INTO `maintenance` (`id_maintenance`, `id_bus`, `type`, `date_debut`, `date_fin`, `statut`) VALUES
(1, 5, 'CORRECTIVE', '2026-11-03', NULL, 'EN_COURS'),
(2, 1, 'PREVENTIVE', '2026-09-14', '2026-09-15', 'TERMINEE'),
(3, 3, 'PREVENTIVE', '2026-11-20', '2026-11-22', 'PLANIFIEE'),
(4, 2, 'CORRECTIVE', '2026-08-18', '2026-08-19', 'TERMINEE');

--
-- Triggers `maintenance`
--
DELIMITER $$
CREATE TRIGGER `trg_maintenance_ai` AFTER INSERT ON `maintenance` FOR EACH ROW BEGIN
 IF NEW.statut = 'EN_COURS' THEN
 UPDATE bus SET statut = 'EN_MAINTENANCE'
 WHERE id_bus = NEW.id_bus AND statut = 'DISPONIBLE';
 END IF;
END
$$
DELIMITER ;
DELIMITER $$
CREATE TRIGGER `trg_maintenance_au` AFTER UPDATE ON `maintenance` FOR EACH ROW BEGIN
 IF NEW.statut = 'EN_COURS' AND OLD.statut <> 'EN_COURS' THEN
 UPDATE bus SET statut = 'EN_MAINTENANCE'
 WHERE id_bus = NEW.id_bus AND statut = 'DISPONIBLE';
 ELSEIF OLD.statut = 'EN_COURS' AND NEW.statut <> 'EN_COURS' THEN
 IF NOT EXISTS (
 SELECT 1 FROM maintenance
 WHERE id_bus = NEW.id_bus
 AND statut = 'EN_COURS'
 AND id_maintenance <> NEW.id_maintenance
 ) THEN
 UPDATE bus SET statut = 'DISPONIBLE'
 WHERE id_bus = NEW.id_bus AND statut = 'EN_MAINTENANCE';
 END IF;
 END IF;
END
$$
DELIMITER ;

-- --------------------------------------------------------

--
-- Table structure for table `permission`
--

CREATE TABLE `permission` (
  `id_permission` int(10) UNSIGNED NOT NULL,
  `code` varchar(80) NOT NULL,
  `description` varchar(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `permission`
--

INSERT INTO `permission` (`id_permission`, `code`, `description`) VALUES
(1, 'EMPLOYE_LIRE', 'Consulter la liste des employés'),
(2, 'EMPLOYE_GERER', 'Créer, modifier, désactiver des employés'),
(3, 'BUS_LIRE', 'Consulter les bus'),
(4, 'BUS_GERER', 'Créer et modifier les bus'),
(5, 'MAINTENANCE_GERER', 'Gérer les maintenances des bus'),
(6, 'CHAUFFEUR_GERER', 'Gérer les chauffeurs'),
(7, 'TRAJET_GERER', 'Gérer les trajets (itinéraires)'),
(8, 'AFFECTATION_GERER', 'Programmer et modifier les affectations'),
(9, 'PLANNING_CONSULTER', 'Consulter le planning'),
(10, 'INSCRIPTION_CREER', 'Sinscrire à un trajet programmé'),
(11, 'INSCRIPTION_GERER', 'Gérer les inscriptions de tous les employés'),
(12, 'PRESENCE_SAISIR', 'Saisir les présences'),
(13, 'INCIDENT_DECLARER', 'Déclarer un incident'),
(14, 'INCIDENT_GERER', 'Traiter et clôturer les incidents'),
(15, 'RAPPORT_CONSULTER', 'Consulter les statistiques et rapports'),
(16, 'COMPTE_GERER', 'Gérer les comptes utilisateurs, rôles et permissions');

-- --------------------------------------------------------

--
-- Table structure for table `presence`
--

CREATE TABLE `presence` (
  `id_presence` int(10) UNSIGNED NOT NULL,
  `id_inscription` int(10) UNSIGNED NOT NULL,
  `statut` enum('PRESENT','ABSENT','RETARD') NOT NULL,
  `heure_montee` time DEFAULT NULL,
  `remarque` varchar(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `presence`
--

INSERT INTO `presence` (`id_presence`, `id_inscription`, `statut`, `heure_montee`, `remarque`) VALUES
(1, 1, 'PRESENT', '07:00:00', NULL),
(2, 2, 'PRESENT', '07:00:00', NULL),
(3, 3, 'PRESENT', '07:00:00', NULL),
(4, 4, 'PRESENT', '07:00:00', NULL),
(5, 5, 'PRESENT', '07:10:00', NULL),
(6, 6, 'PRESENT', '07:10:00', NULL),
(7, 7, 'RETARD', '07:23:00', 'Monté au dernier arrêt'),
(8, 8, 'PRESENT', '07:25:00', NULL),
(9, 9, 'PRESENT', '07:25:00', NULL),
(10, 10, 'PRESENT', '17:00:00', NULL),
(11, 11, 'ABSENT', NULL, 'Absence non justifiée'),
(12, 12, 'PRESENT', '17:00:00', NULL),
(13, 14, 'PRESENT', '17:00:00', NULL),
(14, 15, 'RETARD', '17:23:00', 'Monté au dernier arrêt'),
(15, 16, 'PRESENT', '17:10:00', NULL),
(16, 17, 'PRESENT', '17:10:00', NULL),
(17, 18, 'PRESENT', '07:00:00', NULL),
(18, 19, 'PRESENT', '07:00:00', NULL),
(19, 20, 'PRESENT', '07:00:00', NULL),
(20, 21, 'PRESENT', '07:00:00', NULL),
(21, 22, 'RETARD', '07:23:00', 'Monté au dernier arrêt'),
(22, 23, 'ABSENT', NULL, 'Absence non justifiée'),
(23, 24, 'PRESENT', '07:10:00', NULL),
(24, 25, 'PRESENT', '07:25:00', NULL),
(25, 26, 'PRESENT', '07:25:00', NULL),
(26, 27, 'PRESENT', '17:00:00', NULL),
(27, 28, 'PRESENT', '17:00:00', NULL),
(28, 29, 'RETARD', '17:08:00', 'Monté au dernier arrêt'),
(29, 30, 'PRESENT', '17:00:00', NULL),
(30, 31, 'PRESENT', '17:00:00', NULL),
(31, 32, 'PRESENT', '17:10:00', NULL),
(32, 33, 'PRESENT', '17:10:00', NULL),
(33, 34, 'ABSENT', NULL, 'Absence non justifiée');

-- --------------------------------------------------------

--
-- Table structure for table `role`
--

CREATE TABLE `role` (
  `id_role` int(10) UNSIGNED NOT NULL,
  `nom` varchar(50) NOT NULL,
  `description` varchar(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `role`
--

INSERT INTO `role` (`id_role`, `nom`, `description`) VALUES
(1, 'ADMIN', 'Administrateur : accès complet, gestion des comptes et des rôles'),
(2, 'GESTIONNAIRE', 'Gestionnaire transport : planning, bus, chauffeurs, affectations, rapports'),
(3, 'CHAUFFEUR', 'Chauffeur : consultation du planning, saisie des présences, déclaration d\'incidents'),
(4, 'EMPLOYE', 'Employé : consultation du planning et inscription aux trajets');

-- --------------------------------------------------------

--
-- Table structure for table `role_permission`
--

CREATE TABLE `role_permission` (
  `id_role` int(10) UNSIGNED NOT NULL,
  `id_permission` int(10) UNSIGNED NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `role_permission`
--

INSERT INTO `role_permission` (`id_role`, `id_permission`) VALUES
(1, 1),
(1, 2),
(1, 3),
(1, 4),
(1, 5),
(1, 6),
(1, 7),
(1, 8),
(1, 9),
(1, 10),
(1, 11),
(1, 12),
(1, 13),
(1, 14),
(1, 15),
(1, 16),
(2, 1),
(2, 2),
(2, 3),
(2, 4),
(2, 5),
(2, 6),
(2, 7),
(2, 8),
(2, 9),
(2, 10),
(2, 11),
(2, 12),
(2, 13),
(2, 14),
(2, 15),
(3, 9),
(3, 12),
(3, 13),
(4, 9),
(4, 10),
(4, 13);

-- --------------------------------------------------------

--
-- Table structure for table `trajet`
--

CREATE TABLE `trajet` (
  `id_trajet` int(10) UNSIGNED NOT NULL,
  `nom` varchar(100) NOT NULL,
  `lieu_depart` varchar(120) NOT NULL,
  `lieu_arrivee` varchar(120) NOT NULL,
  `date_trajet` date DEFAULT NULL,
  `heure_depart` time DEFAULT NULL,
  `statut` enum('PLANIFIE','EN_COURS','TERMINE','ANNULE') DEFAULT 'PLANIFIE'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `trajet`
--

INSERT INTO `trajet` (`id_trajet`, `nom`, `lieu_depart`, `lieu_arrivee`, `date_trajet`, `heure_depart`, `statut`) VALUES
(1, 'Ligne 1 - Centre-ville vers Siège', 'Centre-ville', 'Siège social', NULL, NULL, 'PLANIFIE'),
(2, 'Ligne 2 - Gare vers Zone industrielle', 'Gare centrale', 'Zone industrielle', NULL, NULL, 'PLANIFIE'),
(3, 'Ligne 3 - Les Orangers vers Siège', 'Quartier Les Orangers', 'Siège social', NULL, NULL, 'PLANIFIE'),
(4, 'Ligne 4 - Les Palmiers vers Zone industrielle', 'Résidence Les Palmiers', 'Zone industrielle', NULL, NULL, 'PLANIFIE'),
(5, 'Ligne 5 - Retour du soir (Siège vers Gare)', 'Siège social', 'Gare centrale', NULL, NULL, 'PLANIFIE');

--
-- Indexes for dumped tables
--

--
-- Indexes for table `affectation`
--
ALTER TABLE `affectation`
  ADD PRIMARY KEY (`id_affectation`),
  ADD KEY `idx_affectation_bus_date` (`id_bus`,`date_trajet`),
  ADD KEY `idx_affectation_chauffeur_date` (`id_chauffeur`,`date_trajet`),
  ADD KEY `idx_affectation_trajet_date` (`id_trajet`,`date_trajet`);

--
-- Indexes for table `bus`
--
ALTER TABLE `bus`
  ADD PRIMARY KEY (`id_bus`),
  ADD UNIQUE KEY `uq_bus_immatriculation` (`immatriculation`);

--
-- Indexes for table `chauffeur`
--
ALTER TABLE `chauffeur`
  ADD PRIMARY KEY (`id_chauffeur`),
  ADD UNIQUE KEY `uq_chauffeur_employe` (`id_employe`),
  ADD UNIQUE KEY `uq_chauffeur_permis` (`numero_permis`);

--
-- Indexes for table `compte_utilisateur`
--
ALTER TABLE `compte_utilisateur`
  ADD PRIMARY KEY (`id_compte`),
  ADD UNIQUE KEY `uq_compte_login` (`login`),
  ADD UNIQUE KEY `uq_compte_employe` (`id_employe`),
  ADD KEY `fk_compte_role` (`id_role`);

--
-- Indexes for table `employe`
--
ALTER TABLE `employe`
  ADD PRIMARY KEY (`id_employe`),
  ADD UNIQUE KEY `uq_employe_matricule` (`matricule`),
  ADD UNIQUE KEY `uq_employe_email` (`email`);

--
-- Indexes for table `incident`
--
ALTER TABLE `incident`
  ADD PRIMARY KEY (`id_incident`),
  ADD KEY `fk_incident_affectation` (`id_affectation`),
  ADD KEY `fk_incident_compte` (`id_compte`);

--
-- Indexes for table `inscription`
--
ALTER TABLE `inscription`
  ADD PRIMARY KEY (`id_inscription`),
  ADD UNIQUE KEY `uq_inscription_employe_affectation` (`id_employe`,`id_affectation`),
  ADD KEY `idx_inscription_affectation` (`id_affectation`);

--
-- Indexes for table `maintenance`
--
ALTER TABLE `maintenance`
  ADD PRIMARY KEY (`id_maintenance`),
  ADD KEY `fk_maintenance_bus` (`id_bus`);

--
-- Indexes for table `permission`
--
ALTER TABLE `permission`
  ADD PRIMARY KEY (`id_permission`),
  ADD UNIQUE KEY `uq_permission_code` (`code`);

--
-- Indexes for table `presence`
--
ALTER TABLE `presence`
  ADD PRIMARY KEY (`id_presence`),
  ADD UNIQUE KEY `uq_presence_inscription` (`id_inscription`);

--
-- Indexes for table `role`
--
ALTER TABLE `role`
  ADD PRIMARY KEY (`id_role`),
  ADD UNIQUE KEY `uq_role_nom` (`nom`);

--
-- Indexes for table `role_permission`
--
ALTER TABLE `role_permission`
  ADD PRIMARY KEY (`id_role`,`id_permission`),
  ADD KEY `fk_rp_permission` (`id_permission`);

--
-- Indexes for table `trajet`
--
ALTER TABLE `trajet`
  ADD PRIMARY KEY (`id_trajet`),
  ADD UNIQUE KEY `uq_trajet_nom` (`nom`);

--
-- AUTO_INCREMENT for dumped tables
--

--
-- AUTO_INCREMENT for table `affectation`
--
ALTER TABLE `affectation`
  MODIFY `id_affectation` int(10) UNSIGNED NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT for table `bus`
--
ALTER TABLE `bus`
  MODIFY `id_bus` int(10) UNSIGNED NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT for table `chauffeur`
--
ALTER TABLE `chauffeur`
  MODIFY `id_chauffeur` int(10) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=6;

--
-- AUTO_INCREMENT for table `compte_utilisateur`
--
ALTER TABLE `compte_utilisateur`
  MODIFY `id_compte` int(10) UNSIGNED NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT for table `employe`
--
ALTER TABLE `employe`
  MODIFY `id_employe` int(10) UNSIGNED NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT for table `incident`
--
ALTER TABLE `incident`
  MODIFY `id_incident` int(10) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=6;

--
-- AUTO_INCREMENT for table `inscription`
--
ALTER TABLE `inscription`
  MODIFY `id_inscription` int(10) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=67;

--
-- AUTO_INCREMENT for table `maintenance`
--
ALTER TABLE `maintenance`
  MODIFY `id_maintenance` int(10) UNSIGNED NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT for table `permission`
--
ALTER TABLE `permission`
  MODIFY `id_permission` int(10) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=17;

--
-- AUTO_INCREMENT for table `presence`
--
ALTER TABLE `presence`
  MODIFY `id_presence` int(10) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=34;

--
-- AUTO_INCREMENT for table `role`
--
ALTER TABLE `role`
  MODIFY `id_role` int(10) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=5;

--
-- AUTO_INCREMENT for table `trajet`
--
ALTER TABLE `trajet`
  MODIFY `id_trajet` int(10) UNSIGNED NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=6;

--
-- Constraints for dumped tables
--

--
-- Constraints for table `affectation`
--
ALTER TABLE `affectation`
  ADD CONSTRAINT `fk_affectation_bus` FOREIGN KEY (`id_bus`) REFERENCES `bus` (`id_bus`) ON UPDATE CASCADE,
  ADD CONSTRAINT `fk_affectation_chauffeur` FOREIGN KEY (`id_chauffeur`) REFERENCES `chauffeur` (`id_chauffeur`) ON UPDATE CASCADE,
  ADD CONSTRAINT `fk_affectation_trajet` FOREIGN KEY (`id_trajet`) REFERENCES `trajet` (`id_trajet`) ON UPDATE CASCADE;

--
-- Constraints for table `chauffeur`
--
ALTER TABLE `chauffeur`
  ADD CONSTRAINT `fk_chauffeur_employe` FOREIGN KEY (`id_employe`) REFERENCES `employe` (`id_employe`) ON UPDATE CASCADE;

--
-- Constraints for table `compte_utilisateur`
--
ALTER TABLE `compte_utilisateur`
  ADD CONSTRAINT `fk_compte_employe` FOREIGN KEY (`id_employe`) REFERENCES `employe` (`id_employe`) ON UPDATE CASCADE,
  ADD CONSTRAINT `fk_compte_role` FOREIGN KEY (`id_role`) REFERENCES `role` (`id_role`) ON UPDATE CASCADE;

--
-- Constraints for table `incident`
--
ALTER TABLE `incident`
  ADD CONSTRAINT `fk_incident_affectation` FOREIGN KEY (`id_affectation`) REFERENCES `affectation` (`id_affectation`) ON UPDATE CASCADE,
  ADD CONSTRAINT `fk_incident_compte` FOREIGN KEY (`id_compte`) REFERENCES `compte_utilisateur` (`id_compte`) ON UPDATE CASCADE;

--
-- Constraints for table `inscription`
--
ALTER TABLE `inscription`
  ADD CONSTRAINT `fk_inscription_affectation` FOREIGN KEY (`id_affectation`) REFERENCES `affectation` (`id_affectation`) ON UPDATE CASCADE,
  ADD CONSTRAINT `fk_inscription_employe` FOREIGN KEY (`id_employe`) REFERENCES `employe` (`id_employe`) ON UPDATE CASCADE;

--
-- Constraints for table `maintenance`
--
ALTER TABLE `maintenance`
  ADD CONSTRAINT `fk_maintenance_bus` FOREIGN KEY (`id_bus`) REFERENCES `bus` (`id_bus`) ON UPDATE CASCADE;

--
-- Constraints for table `presence`
--
ALTER TABLE `presence`
  ADD CONSTRAINT `fk_presence_inscription` FOREIGN KEY (`id_inscription`) REFERENCES `inscription` (`id_inscription`) ON UPDATE CASCADE;

--
-- Constraints for table `role_permission`
--
ALTER TABLE `role_permission`
  ADD CONSTRAINT `fk_rp_permission` FOREIGN KEY (`id_permission`) REFERENCES `permission` (`id_permission`) ON DELETE CASCADE ON UPDATE CASCADE,
  ADD CONSTRAINT `fk_rp_role` FOREIGN KEY (`id_role`) REFERENCES `role` (`id_role`) ON DELETE CASCADE ON UPDATE CASCADE;
COMMIT;

/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
