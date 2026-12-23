# PartyTV — Règle Obligatoire : Arrêt en cas d'échec de génération d'asset

Si une génération d'image ou d'asset (`image-generator`) échoue (ex. erreur serveur HTTP 503, timeout, ou rendu non conforme) :

1. **Interdiction d'improviser** : Ne jamais continuer à modifier le code ou à recycler un ancien visuel/layout en faisant comme si la base existait.
2. **Arrêt immédiat** : Stopper la tâche en cours, informer clairement l'utilisateur de l'échec de génération, et attendre son feu vert (réessayer la génération ou changer d'approche) avant de toucher au code.
