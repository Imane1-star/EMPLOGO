package com.emplogo.model;

import java.time.LocalDateTime;

/** Informations non sensibles affichées dans la liste des comptes. */
public record CompteUtilisateur(int id, String login, String role, LocalDateTime derniereConnexion, boolean actif) {}
