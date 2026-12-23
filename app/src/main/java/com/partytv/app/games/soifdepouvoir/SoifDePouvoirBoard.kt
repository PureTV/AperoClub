package com.partytv.app.games.soifdepouvoir

object SoifDePouvoirBoard {

    val tiles: List<SoifTile> = listOf(
        // Bottom row (0..10)
        SoifTile(0, "L'Apéro Commence", SoifTileType.START, subtitle = "+200 € (+300 € pile)"),
        SoifTile(1, "Le Kebab de 3h", SoifTileType.PROPERTY, SoifColorGroup.BROWN, price = 60, baseRent = 2, houseCost = 50, rentLevels = listOf(2, 10, 30, 90, 160, 250)),
        SoifTile(2, "Soirée Arrosée", SoifTileType.SOIREE, subtitle = "Carte Événement"),
        SoifTile(3, "La Baraque à Frites", SoifTileType.PROPERTY, SoifColorGroup.BROWN, price = 60, baseRent = 4, houseCost = 50, rentLevels = listOf(4, 20, 60, 180, 320, 450)),
        SoifTile(4, "Note Salée", SoifTileType.TAX, taxAmount = 100, subtitle = "-100 €"),
        SoifTile(5, "Le Noctilien", SoifTileType.TRANSPORT, price = 200, baseRent = 25),
        SoifTile(6, "Le PMU du Coin", SoifTileType.PROPERTY, SoifColorGroup.LIGHT_BLUE, price = 100, baseRent = 6, houseCost = 50, rentLevels = listOf(6, 30, 90, 270, 400, 550)),
        SoifTile(7, "Coup de Chance", SoifTileType.CHANCE, subtitle = "Carte Chance"),
        SoifTile(8, "Le Bar Tabac", SoifTileType.PROPERTY, SoifColorGroup.LIGHT_BLUE, price = 100, baseRent = 6, houseCost = 50, rentLevels = listOf(6, 30, 90, 270, 400, 550)),
        SoifTile(9, "Le Zinc du Quartier", SoifTileType.PROPERTY, SoifColorGroup.LIGHT_BLUE, price = 120, baseRent = 8, houseCost = 50, rentLevels = listOf(8, 40, 100, 300, 450, 600)),

        // Left column (10..19)
        SoifTile(10, "Cellule de Dégrisement", SoifTileType.JAIL, subtitle = "Visite ou garde à vue"),
        SoifTile(11, "Le Pub Irlandais", SoifTileType.PROPERTY, SoifColorGroup.PINK, price = 140, baseRent = 10, houseCost = 100, rentLevels = listOf(10, 50, 150, 450, 625, 750)),
        SoifTile(12, "Fournisseur Glaçons", SoifTileType.UTILITY, price = 150, baseRent = 20),
        SoifTile(13, "La Brasserie", SoifTileType.PROPERTY, SoifColorGroup.PINK, price = 140, baseRent = 10, houseCost = 100, rentLevels = listOf(10, 50, 150, 450, 625, 750)),
        SoifTile(14, "Le Bar à Bières", SoifTileType.PROPERTY, SoifColorGroup.PINK, price = 160, baseRent = 12, houseCost = 100, rentLevels = listOf(12, 60, 180, 500, 700, 900)),
        SoifTile(15, "Trottinette Électrique", SoifTileType.TRANSPORT, price = 200, baseRent = 25),
        SoifTile(16, "Le Bar à Cocktails", SoifTileType.PROPERTY, SoifColorGroup.ORANGE, price = 180, baseRent = 14, houseCost = 100, rentLevels = listOf(14, 70, 200, 550, 750, 950)),
        SoifTile(17, "Soirée Arrosée", SoifTileType.SOIREE, subtitle = "Carte Événement"),
        SoifTile(18, "Le Speakeasy", SoifTileType.PROPERTY, SoifColorGroup.ORANGE, price = 180, baseRent = 14, houseCost = 100, rentLevels = listOf(14, 70, 200, 550, 750, 950)),
        SoifTile(19, "Le Rooftop", SoifTileType.PROPERTY, SoifColorGroup.ORANGE, price = 200, baseRent = 16, houseCost = 100, rentLevels = listOf(16, 80, 220, 600, 800, 1000)),

        // Top row (20..29)
        SoifTile(20, "Vestiaire Gratuit", SoifTileType.FREE_PARKING, subtitle = "Cagnotte des amendes"),
        SoifTile(21, "La Boîte Rétro", SoifTileType.PROPERTY, SoifColorGroup.RED, price = 220, baseRent = 18, houseCost = 150, rentLevels = listOf(18, 90, 250, 700, 875, 1050)),
        SoifTile(22, "Coup de Chance", SoifTileType.CHANCE, subtitle = "Carte Chance"),
        SoifTile(23, "Le Karaoké", SoifTileType.PROPERTY, SoifColorGroup.RED, price = 220, baseRent = 18, houseCost = 150, rentLevels = listOf(18, 90, 250, 700, 875, 1050)),
        SoifTile(24, "Le Comedy Club", SoifTileType.PROPERTY, SoifColorGroup.RED, price = 240, baseRent = 20, houseCost = 150, rentLevels = listOf(20, 100, 300, 750, 925, 1100)),
        SoifTile(25, "Le VTC", SoifTileType.TRANSPORT, price = 200, baseRent = 25),
        SoifTile(26, "Le Club Électro", SoifTileType.PROPERTY, SoifColorGroup.YELLOW, price = 260, baseRent = 22, houseCost = 150, rentLevels = listOf(22, 110, 330, 800, 975, 1150)),
        SoifTile(27, "La Discothèque", SoifTileType.PROPERTY, SoifColorGroup.YELLOW, price = 260, baseRent = 22, houseCost = 150, rentLevels = listOf(22, 110, 330, 800, 975, 1150)),
        SoifTile(28, "Brasserie Artisanale", SoifTileType.UTILITY, price = 150, baseRent = 20),
        SoifTile(29, "La Plage Privée", SoifTileType.PROPERTY, SoifColorGroup.YELLOW, price = 280, baseRent = 24, houseCost = 150, rentLevels = listOf(24, 120, 360, 850, 1025, 1200)),

        // Right column (30..39)
        SoifTile(30, "Contrôle d'Alcoolémie", SoifTileType.GO_TO_JAIL, subtitle = "Direction Cellule !"),
        SoifTile(31, "Le Casino Clandestin", SoifTileType.PROPERTY, SoifColorGroup.GREEN, price = 300, baseRent = 26, houseCost = 200, rentLevels = listOf(26, 130, 390, 900, 1100, 1275)),
        SoifTile(32, "Le Lounge VIP", SoifTileType.PROPERTY, SoifColorGroup.GREEN, price = 300, baseRent = 26, houseCost = 200, rentLevels = listOf(26, 130, 390, 900, 1100, 1275)),
        SoifTile(33, "Soirée Arrosée", SoifTileType.SOIREE, subtitle = "Carte Événement"),
        SoifTile(34, "Le Palace", SoifTileType.PROPERTY, SoifColorGroup.GREEN, price = 320, baseRent = 28, houseCost = 200, rentLevels = listOf(28, 150, 450, 1000, 1200, 1400)),
        SoifTile(35, "L'Hélicoptère Privé", SoifTileType.TRANSPORT, price = 200, baseRent = 25),
        SoifTile(36, "Coup de Chance", SoifTileType.CHANCE, subtitle = "Carte Chance"),
        SoifTile(37, "Le Yacht Privé", SoifTileType.PROPERTY, SoifColorGroup.DARK_BLUE, price = 350, baseRent = 35, houseCost = 200, rentLevels = listOf(35, 175, 500, 1100, 1300, 1500)),
        SoifTile(38, "Tournée Générale", SoifTileType.TAX, taxAmount = 200, subtitle = "-200 €"),
        SoifTile(39, "L'Île VIP", SoifTileType.PROPERTY, SoifColorGroup.DARK_BLUE, price = 400, baseRent = 50, houseCost = 200, rentLevels = listOf(50, 200, 600, 1400, 1700, 2000))
    )

    // 16 Coup de Chance cards (classic Chance mechanics, Apéro theme)
    val chanceCards: List<SoifCard> = listOf(
        SoifCard("c1", "CHANCE", "Happy Hour !", "Avancez jusqu'à L'Apéro Commence (touchez 200 €).", moveTo = 0),
        SoifCard("c2", "CHANCE", "Soirée au Comedy Club", "Rendez-vous au Comedy Club !", moveTo = 24),
        SoifCard("c3", "CHANCE", "Apéro au Pub Irlandais", "Avancez jusqu'au Pub Irlandais.", moveTo = 11),
        SoifCard("c4", "CHANCE", "Direction Le Noctilien", "Prenez le Noctilien !", moveTo = 5),
        SoifCard("c5", "CHANCE", "Invitation sur L'Île VIP", "Avancez jusqu'à L'Île VIP.", moveTo = 39),
        SoifCard("c6", "CHANCE", "Pari sportif gagnant", "Votre combiné passe ! La banque vous verse 150 €.", cashDelta = 150),
        SoifCard("c7", "CHANCE", "Billet dans le manteau", "Vous retrouvez un billet de 50 €.", cashDelta = 50),
        SoifCard("c8", "CHANCE", "Pass VIP", "Vous êtes libéré(e) de Cellule de Dégrisement (carte conservable).", getOutOfJail = true),
        SoifCard("c9", "CHANCE", "Oubli de veste", "Reculez de 3 cases.", moveSteps = -3),
        SoifCard("c10", "CHANCE", "Contrôle surprise", "Direction Cellule de Dégrisement !", goToJail = true),
        SoifCard("c11", "CHANCE", "Rénovation des bars", "Payez 25 € par Niveau d'Ambiance et 100 € par Complexe Ultra-VIP.", repairPerHouse = 25, repairPerHotel = 100),
        SoifCard("c12", "CHANCE", "Amende pour tapage", "Payez 15 € d'amende.", cashDelta = -15),
        SoifCard("c13", "CHANCE", "Tournée générale", "Payez 50 € à chaque joueur.", payToAll = 50),
        SoifCard("c14", "CHANCE", "Remboursement barman", "Erreur sur l'addition : +100 €.", cashDelta = 100),
        SoifCard("c15", "CHANCE", "Uber majoré", "Course de nuit : -50 €.", cashDelta = -50),
        SoifCard("c16", "CHANCE", "Pourboire royal", "Vous gagnez 200 € au tournoi de fléchettes.", cashDelta = 200)
    )

    // 16 Soirée Arrosée cards (classic Community Chest mechanics, Apéro theme)
    val soireeCards: List<SoifCard> = listOf(
        SoifCard("s1", "SOIREE", "L'Apéro Commence !", "Avancez jusqu'au Départ (+200 €).", moveTo = 0),
        SoifCard("s2", "SOIREE", "Erreur de caisse", "Le barman vous rend trop : +200 €.", cashDelta = 200),
        SoifCard("s3", "SOIREE", "Photo dossier !", "Payez 50 € pour la supprimer des réseaux.", cashDelta = -50),
        SoifCard("s4", "SOIREE", "Vente de bouteilles", "Vous revendez vos bouteilles : +50 €.", cashDelta = 50),
        SoifCard("s5", "SOIREE", "Bracelet VIP", "Sortez de Cellule de Dégrisement gratuitement (carte conservable).", getOutOfJail = true),
        SoifCard("s6", "SOIREE", "Trop d'ambiance", "Direction Cellule de Dégrisement !", goToJail = true),
        SoifCard("s7", "SOIREE", "C'est votre anniversaire !", "Chaque joueur vous offre 10 €.", collectFromAll = 10),
        SoifCard("s8", "SOIREE", "Remboursement caution", "La salle rend la caution : +100 €.", cashDelta = 100),
        SoifCard("s9", "SOIREE", "Cachet DJ", "Vous avez mixé 1h : +20 €.", cashDelta = 20),
        SoifCard("s10", "SOIREE", "Verre cassé", "Vous remboursez la casse : -100 €.", cashDelta = -100),
        SoifCard("s11", "SOIREE", "Platine HS", "Vous renversez un verre sur le DJ : -50 €.", cashDelta = -50),
        SoifCard("s12", "SOIREE", "Prime de soirée", "Vous recevez 25 € de pourboires.", cashDelta = 25),
        SoifCard("s13", "SOIREE", "Taxe SACEM", "Payez 40 € par Niveau d'Ambiance et 115 € par Complexe Ultra-VIP.", repairPerHouse = 40, repairPerHotel = 115),
        SoifCard("s14", "SOIREE", "Concours de Karaoké", "Vous finissez 2e : +10 €.", cashDelta = 10),
        SoifCard("s15", "SOIREE", "Héritage du tonton", "Tonton vous paie votre soirée : +100 €.", cashDelta = 100),
        SoifCard("s16", "SOIREE", "Gros gain au PMU", "Le cheval n°7 gagne : +100 €.", cashDelta = 100)
    )
}
