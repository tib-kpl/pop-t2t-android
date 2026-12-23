package com.cleverdee.pop3;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* The launcher's text: English in the code, French when the phone's language is French. tr() maps an English
   string to its French one (exact strings first, then patterns for the ones with a number or a name in them) and
   returns anything it doesn't know unchanged. Ui.text, the buttons and the status lines all go through it. */
final class L {
    private static final Map<String, String> FR = new HashMap<>();
    private static final String[][] RULES = {
        { "Version (.*) is available: tap Check for updates", "La version $1 est disponible : touchez Rechercher des mises à jour" },
        { "Storage: internal", "Stockage : interne" },
        { "Storage: SD card", "Stockage : carte SD" },
        { "Internal storage {2}\\((.*) GB free\\)", "Stockage interne  ($1 Go libres)" },
        { "SD card {2}\\((.*) GB free\\)", "Carte SD  ($1 Go libres)" },
        { "Not enough free space: this needs about (.*) GB and the phone has (.*) GB free\\.",
          "Pas assez d'espace libre : il faut environ $1 Go et l'appareil en a $2 Go de libres." },
        { "(.*) isn't a \\.zip\\. Make a \\.zip of the installed game folder \\(see How do I get the files\\?\\)\\.",
          "$1 n'est pas un .zip. Faites un .zip du dossier du jeu installé (voir Comment obtenir les fichiers ?)." },
        { "That file couldn't be read as a \\.zip file\\.", "Ce fichier n'a pas pu être lu comme un fichier .zip." },
        { "(.*) couldn't be read as a \\.zip file\\.", "$1 n'a pas pu être lu comme un fichier .zip." },
        { "Reading the files failed: (.*)", "La lecture des fichiers a échoué : $1" },
        { "There's no pop3\\.exe in that folder\\..*",
          "Il n'y a pas de pop3.exe dans ce dossier. Choisissez le dossier du jeu Prince of Persia : Les Deux Royaumes "
          + "(celui qui contient pop3.exe, pop3.bf et Video)." },
        { "There's no pop3\\.exe in it\\..*",
          "Il n'y a pas de pop3.exe dedans. Zippez le dossier du jeu Prince of Persia : Les Deux Royaumes "
          + "(celui qui contient pop3.exe, pop3.bf et Video)." },
        { "pop3\\.bf isn't next to POP3\\.EXE\\..*", "pop3.bf n'est pas à côté de POP3.EXE. Copiez tout le dossier du jeu installé." },
        { "You can delete (.*) now to free up space\\. The game doesn't need it any more\\.",
          "Vous pouvez supprimer $1 maintenant pour libérer de l'espace. Le jeu n'en a plus besoin." },
        { "You have the latest version \\((.*)\\)\\.", "Vous avez la dernière version ($1)." },
        { "Version (.*) \\(you have (.*)\\)", "Version $1 (vous avez $2)" },
        { "Update now( \\(.* MB\\))?", "Mettre à jour maintenant$1" },
        { "Downloading version (.*)\\.\\.\\.", "Téléchargement de la version $1..." },
        { "Downloading\\.\\.\\. (.*)", "Téléchargement... $1" },
        { "The download stopped: (.*)", "Le téléchargement s'est arrêté : $1" },
        { "The update didn't install: (.*)", "La mise à jour ne s'est pas installée : $1" },
        { "The update didn't install\\.", "La mise à jour ne s'est pas installée." },
        { "Copying the game files\\.\\.\\.( .*)?", "Copie des fichiers du jeu...$1" },
        { "Preparing game files\\.\\.\\.( .*)?", "Préparation des fichiers du jeu...$1" },
        { "Couldn't unpack the game files:\\n(.*)\\n\\nFree up some storage and open the game again\\.",
          "Impossible de décompresser les fichiers du jeu :\n$1\n\nLibérez de l'espace de stockage et relancez le jeu." },
    };
    private static final Pattern[] PATTERNS = new Pattern[RULES.length];

    static {
        for (int i = 0; i < RULES.length; i++) PATTERNS[i] = Pattern.compile(RULES[i][0], Pattern.DOTALL);
        String[][] m = {
            { "for Android", "pour Android" },
            { "Jump", "Saut" }, { "Attack", "Attaque" }, { "Wall/Block", "Mur/Parade" }, { "Speed kill", "Mise à mort" },
            { "Down", "Bas" }, { "Rewind", "Rembobiner" }, { "Camera", "Caméra" }, { "Look", "Regarder" }, { "Enter", "Entrée" },
            { "Select", "Valider" }, { "Skip", "Passer" }, { "Close", "Fermer" },
            { "SETTINGS", "RÉGLAGES" }, { "Controls", "Commandes" }, { "Dynamic", "Dynamiques" },
            { "Classic controller", "Manette classique" }, { "Camera drag", "Glissement caméra" },
            { "Drag the view", "Faire glisser la vue" }, { "Turn the head", "Tourner la tête" }, { "Camera speed", "Vitesse caméra" },
            { "Slow", "Lente" }, { "Normal", "Normale" }, { "Fast", "Rapide" }, { "Button opacity", "Opacité des boutons" },
            { "Move and resize buttons", "Déplacer / redimensionner" }, { "FPS counter: on", "Compteur d'IPS : oui" },
            { "FPS counter: off", "Compteur d'IPS : non" }, { "Edit: ", "Édition : " }, { "Menus", "Menus" },
            { "Cut-scene", "Cinématique" }, { "Drag to move, pinch to resize", "Glisser pour déplacer, pincer pour redimensionner" },
            { "Reset layout", "Réinitialiser" }, { "Done", "Terminé" },
            { "Made by Cleverdee", "Créé par Cleverdee" },
            { "Play", "Jouer" },
            { "Resolution", "Résolution" },
            { "Language", "Langue" },
            { "Auto", "Auto" },
            { "Game files", "Fichiers du jeu" },
            { "Check for updates", "Mises à jour" },
            { "Report a problem", "Signaler un problème" },
            { "No browser found", "Aucun navigateur trouvé" },
            { "The game closed unexpectedly", "Le jeu s'est fermé de façon inattendue" },
            { "Help get it fixed: share or copy the crash report and send it to the developer any way you like, "
              + "on Reddit, GitHub or in a message. It has your phone model, Android version and the game's log; "
              + "nothing personal.",
              "Aidez à corriger le problème : partagez ou copiez le rapport de plantage et envoyez-le au développeur comme vous voulez, "
              + "sur Reddit, GitHub ou par message. Il contient le modèle de votre appareil, la version d'Android et le journal du jeu ; "
              + "rien de personnel." },
            { "Share report", "Partager le rapport" },
            { "Copy report", "Copier le rapport" },
            { "Copied", "Copié" },
            { "Resume", "Reprendre" },
            { "Back to launcher", "Retour au lanceur" },
            { "Quit", "Quitter" },
            { "Continue", "Continuer" },
            { "Send the crash report", "Envoyer le rapport de plantage" },
            { "Game files are installed.", "Les fichiers du jeu sont installés." },
            { "Replace them with another copy:", "Remplacer par une autre copie :" },
            { "This app needs the game files from your own PC copy of Prince of Persia: The Two Thrones.",
              "Cette application a besoin des fichiers du jeu de votre propre copie PC de Prince of Persia : Les Deux Royaumes." },
            { "Choose a .zip file", "Choisir un fichier .zip" },
            { "Choose a folder", "Choisir un dossier" },
            { "How do I get the files?", "Comment obtenir les fichiers ?" },
            { "Delete game files", "Supprimer les fichiers du jeu" },
            { "They're copied into the app. Your saves are kept.", "Ils sont copiés dans l'application. Vos sauvegardes sont conservées." },
            { "Where to keep the game files", "Où garder les fichiers du jeu" },
            { "Cancel", "Annuler" },
            { "Getting the game files", "Obtenir les fichiers du jeu" },
            { "1. On your PC, find the folder Prince of Persia: The Two Thrones is installed in. For the GOG copy it's "
              + "usually\nC:\\Program Files (x86)\\GOG Galaxy\\Games\\Prince of Persia The Two Thrones\n"
              + "and has pop3.exe, pop3.bf and the Video folder in it.",
              "1. Sur votre PC, trouvez le dossier où Prince of Persia : Les Deux Royaumes est installé. Pour la version GOG, c'est "
              + "en général\nC:\\Program Files (x86)\\GOG Galaxy\\Games\\Prince of Persia The Two Thrones\n"
              + "et il contient pop3.exe, pop3.bf et le dossier Video. (Steam : steamapps\\common\\Prince of Persia Two Thrones.)" },
            { "2. Copy pop3.exe as GOG installed it: the app runs the packed exe as it is. (One unpacked with PrepareGame.bat or upx -d works too.)",
              "2. Copiez pop3.exe tel que GOG l'a installé : l'application exécute l'exe compressé tel quel. (Un exe décompressé avec PrepareGame.bat ou upx -d fonctionne aussi.)" },
            { "3. Copy that folder to your phone (with a USB cable, a memory card or any app you like), or zip it "
              + "first: right-click > Compress to > ZIP File.",
              "3. Copiez ce dossier sur votre appareil (par câble USB, carte mémoire ou toute application), ou zippez-le "
              + "d'abord : clic droit > Envoyer vers > Dossier compressé." },
            { "4. Come back here, tap \"Choose a folder\" or \"Choose a .zip file\" and pick it.",
              "4. Revenez ici, touchez « Choisir un dossier » ou « Choisir un fichier .zip » et sélectionnez-le." },
            { "The game disc and its installer won't work: it has to be the installed game.",
              "Le disque du jeu et son installateur ne fonctionnent pas : il faut le jeu installé." },
            { "Back", "Retour" },
            { "Delete the game files?", "Supprimer les fichiers du jeu ?" },
            { "This frees the space they take. Your saves and settings stay, and you can add the files again later.",
              "Cela libère l'espace qu'ils occupent. Vos sauvegardes et réglages restent, et vous pourrez rajouter les fichiers plus tard." },
            { "Delete", "Supprimer" },
            { "Couldn't add the game files", "Impossible d'ajouter les fichiers du jeu" },
            { "Try again", "Réessayer" },
            { "This phone has no file picker for that. Try the other option.",
              "Cet appareil n'a pas de sélecteur de fichiers pour cela. Essayez l'autre option." },
            { "A different version of the game", "Une version différente du jeu" },
            { "This pop3.exe isn't the version this app was made from, so the game will probably not start. "
              + "The app needs the pop3.exe of the GOG release, as installed (packed) or unpacked with upx -d.",
              "Ce pop3.exe n'est pas la version dont cette application est issue, le jeu ne démarrera donc probablement pas. "
              + "L'application a besoin du pop3.exe de la version GOG, tel qu'installé (compressé) ou décompressé avec upx -d." },
            { "Try it anyway", "Essayer quand même" },
            { "Choose other files", "Choisir d'autres fichiers" },
            { "Game files added", "Fichiers du jeu ajoutés" },
            { "the .zip", "le .zip" },
            { "Delete it and play", "Le supprimer et jouer" },
            { "Keep it and play", "Le garder et jouer" },
            { "Couldn't delete it from here: delete it in your file manager",
              "Suppression impossible d'ici : supprimez-le dans votre gestionnaire de fichiers" },
            { "Preparing game files... (first launch only)", "Préparation des fichiers du jeu... (premier lancement seulement)" },
            { "Looking at the files...", "Examen des fichiers..." },
            { "Checking the game version...", "Vérification de la version du jeu..." },
            { "Updates", "Mises à jour" },
            { "Checking for updates...", "Recherche de mises à jour..." },
            { "Couldn't reach GitHub. Check your internet connection and try again.",
              "Impossible de joindre GitHub. Vérifiez votre connexion Internet et réessayez." },
            { "Update available", "Mise à jour disponible" },
            { "Your game files, saves, mods and settings stay.", "Vos fichiers de jeu, sauvegardes, mods et réglages restent." },
            { "Not now", "Pas maintenant" },
            { "One more step", "Une dernière étape" },
            { "Android asks you to allow this app to install updates. On the next screen, switch on "
              + "\"Allow from this source\", then come back.",
              "Android demande d'autoriser cette application à installer des mises à jour. Sur l'écran suivant, activez "
              + "« Autoriser depuis cette source », puis revenez." },
            { "Open the setting", "Ouvrir le réglage" },
            { "Updating", "Mise à jour" },
            { "Installing...", "Installation..." },
            { "The update was cancelled.", "La mise à jour a été annulée." },
            { "This update can't install over your version (it was built differently). Download it from "
              + "the GitHub releases page instead.",
              "Cette mise à jour ne peut pas s'installer par-dessus votre version (elle a été compilée différemment). "
              + "Téléchargez-la plutôt depuis la page des versions GitHub." },
        };
        for (String[] e : m) FR.put(e[0], e[1]);
    }

    static boolean french() { return "fr".equals(Locale.getDefault().getLanguage()); }

    static String tr(String en) {
        if (en == null || !french()) return en;
        String s = FR.get(en);
        if (s != null) return s;
        for (int i = 0; i < RULES.length; i++) {
            Matcher m = PATTERNS[i].matcher(en);
            if (m.matches()) return m.replaceFirst(RULES[i][1]);
        }
        return en;
    }

    private L() { }
}
