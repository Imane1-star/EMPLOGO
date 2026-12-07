package com.emplogo.model;

import com.emplogo.model.enums.Role;

public class Administrateur extends Utilisateur {

    public Administrateur() {
        super();
        setRole(Role.ADMINISTRATEUR);
    }

    public Administrateur(int idUtilisateur, String login, String motDePasseHache, boolean actif) {
        super(idUtilisateur, login, motDePasseHache, actif, Role.ADMINISTRATEUR);
    }

    public void gererComptes() {}

    public void gererRoles() {}
}