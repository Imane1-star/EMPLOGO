USE employgo;

UPDATE compte_utilisateur
SET actif = 0, mot_de_passe_hash = '!RESET_REQUIRED!'
WHERE login IN ('karim.benali', 'sophie.martin', 'youssef.haddad', 'marc.dubois',
                'amina.berrada', 'julien.moreau', 'admin.technique');
