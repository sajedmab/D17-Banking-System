# Sécurité minimale attendue pour la maquette
- Hasher le PIN (BCrypt/Argon2), ne jamais le journaliser ni le retourner par API.
- OTP aléatoire, durée de vie courte (5 minutes), usage unique, limite de tentatives.
- Ne pas mettre de secret SMTP dans Git ; utiliser des variables d'environnement.
- Ne pas stocker le numéro complet de carte, le CVV, ni des données d'authentification bancaire.
- Masquer CNI et téléphone dans les logs et réponses non nécessaires.
- Les identifiants PostgreSQL fournis dans Compose sont réservés au développement local.
