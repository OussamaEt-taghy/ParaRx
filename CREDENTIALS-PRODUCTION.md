# 🔐 CREDENTIALS DE PRODUCTION - ParaRx

## ⚠️ IMPORTANT - DOCUMENT CONFIDENTIEL

Ce document contient les identifiants par défaut de l'application ParaRx en mode production.
**À conserver en lieu sûr et ne JAMAIS versionner dans Git.**

---

## 📊 Base de Données PostgreSQL

### Connexion PostgreSQL
- **Host**: localhost
- **Port**: 5432
- **Nom de la base**: `pararx_db`
- **Utilisateur**: `pararx_user`
- **Mot de passe**: `ParaRx2024!Secure#`

### Important
- Ces credentials sont utilisés par l'application pour se connecter à PostgreSQL
- PostgreSQL sera installé automatiquement avec l'installeur
- Le mot de passe sera configuré automatiquement lors de l'installation

---

## 👥 Utilisateurs de l'Application

### Administrateur
- **Username**: `admin`
- **Mot de passe par défaut**: `Admin@ParaRx2024!`
- **Rôle**: ADMIN (accès complet)

### Vendeur
- **Username**: `seller`
- **Mot de passe par défaut**: `Seller@ParaRx2024!`
- **Rôle**: SELLER (accès limité au POS)

---

## 📝 Instructions pour le Client

### Première connexion
1. Lancez l'application ParaRx
2. Connectez-vous avec l'utilisateur **admin** et le mot de passe ci-dessus
3. **CHANGEZ IMMÉDIATEMENT LE MOT DE PASSE** depuis le menu Utilisateurs

### Création de nouveaux utilisateurs
1. Connectez-vous en tant qu'admin
2. Allez dans le menu "Gestion des Utilisateurs"
3. Créez des comptes personnalisés pour votre équipe
4. Désactivez ou supprimez les comptes par défaut si nécessaire

---

## 🔄 Changement des mots de passe

### Pour changer le mot de passe d'un utilisateur :
1. Connectez-vous en tant qu'admin
2. Menu → Utilisateurs → Sélectionnez l'utilisateur
3. Cliquez sur "Modifier"
4. Entrez le nouveau mot de passe
5. Enregistrez

### Politique de mot de passe :
- Minimum 8 caractères
- Au moins une majuscule
- Au moins une minuscule
- Au moins un chiffre
- Au moins un caractère spécial (!@#$%^&*)

---

## 🛡️ Sécurité

### Recommandations :
- ✅ Changez TOUS les mots de passe par défaut dès la première installation
- ✅ Utilisez des mots de passe forts et uniques
- ✅ Ne partagez jamais les credentials par email ou message non sécurisé
- ✅ Créez un compte utilisateur unique pour chaque personne
- ✅ Désactivez les comptes qui ne sont plus utilisés
- ✅ Effectuez des sauvegardes régulières de la base de données

### En cas d'oubli du mot de passe :
- Utilisez la fonction "Mot de passe oublié" sur l'écran de connexion
- Un code de récupération sera généré (valide 24h)
- Contactez l'administrateur système si nécessaire

---

## 📞 Support

En cas de problème avec les identifiants ou l'accès à l'application :
- Contactez le support technique ParaRx
- Email: support@pararx.com (remplacer par votre email)
- Téléphone: +212 XXX XXX XXX (remplacer par votre numéro)

---

**Date de création**: 2025-01-05
**Version de l'application**: 1.0.0
**Document confidentiel** - Ne pas diffuser
