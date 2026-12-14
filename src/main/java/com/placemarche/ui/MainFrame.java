package com.placemarche.ui;

import com.placemarche.modele.Adresse;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.Commande;
import com.placemarche.modele.EtatProduit;
import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.PanierItem;
import com.placemarche.modele.Produit;
import com.placemarche.modele.RechercheFacettes;
import com.placemarche.modele.ReleveVendeur;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.AuthService;
import com.placemarche.service.BoutiqueService;
import com.placemarche.service.CatalogueService;
import com.placemarche.service.CommandeService;
import com.placemarche.service.LivraisonService;
import com.placemarche.service.PaiementService;
import com.placemarche.util.FormatUtil;
import com.placemarche.util.SessionManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fenêtre principale Swing complète couvrant les modules A à H :
 * - Recherche à facettes avec comptages et pagination (EF-09..EF-12, EF-30)
 * - Panier, commande multi-vendeurs, paiement mode test, annulation, suivi, avis, facture PDF (EF-16..EF-28, EF-32)
 * - Tableau de bord vendeur, gestion offres/stocks, expéditions, bon de préparation, étiquette, relevé (EF-07..EF-15, EF-23, EF-25, EF-31, EF-32)
 * - Tableau de bord admin, modération boutiques, catégories (EF-03, EF-05, EF-31)
 */
public class MainFrame extends JFrame {
    private static final Color COULEUR_PRIMAIRE = new Color(21, 94, 79);
    private static final Color COULEUR_BARRE = new Color(240, 244, 243);

    private final AuthService authService;
    private final BoutiqueService boutiqueService;
    private final CatalogueService catalogueService;
    private final CommandeService commandeService;
    private final PaiementService paiementService;
    private final LivraisonService livraisonService;
    private final SessionManager session;
    private final boolean modeDemo;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contenuPanel = new JPanel(cardLayout);
    private final JLabel lblUtilisateur = new JLabel("Visiteur (non connecté)");
    private final JLabel lblPanierBadge = new JLabel("Panier : 0");

    private final Map<Long, Offre> panierOffres = new LinkedHashMap<>();
    private final Map<Long, Integer> panierQuantites = new LinkedHashMap<>();

    // Catalogue à facettes
    private JTextField txtRecherche;
    private JComboBox<Categorie> cbCategorie;
    private JTextField txtPrixMin;
    private JTextField txtPrixMax;
    private JTextField txtMarque;
    private JComboBox<String> cbEtatFiltre;
    private JCheckBox chkDisponibles;
    private JComboBox<RechercheFacettes.Tri> cbTri;
    private JTextArea txtFacettesComptages;
    private DefaultTableModel modelOffres;
    private JTable tableOffres;
    private JLabel lblPagination;
    private int pageCatalogue = 0;
    private long totalCatalogue = 0;
    private List<Offre> offresAffichees = new ArrayList<>();

    // Panier & Commandes
    private DefaultTableModel modelPanier;
    private JTable tablePanier;
    private JLabel lblTotalPanier;
    private JComboBox<Adresse> cbAdresses;
    private DefaultTableModel modelCommandes;
    private JTable tableCommandes;
    private List<Commande> commandesClientAffichees = new ArrayList<>();

    // Vendeur
    private JLabel lblDashboardVendeur;
    private DefaultTableModel modelOffresVendeur;
    private JTable tableOffresVendeur;
    private List<Offre> offresVendeurAffichees = new ArrayList<>();
    private JComboBox<Produit> cbProduitsVendeur;
    private DefaultTableModel modelSousCommandesVendeur;
    private JTable tableSousCommandesVendeur;
    private List<SousCommande> sousCommandesVendeurAffichees = new ArrayList<>();

    // Admin
    private JLabel lblDashboardAdmin;
    private DefaultTableModel modelBoutiquesAdmin;
    private JTable tableAdmin;

    public MainFrame(AuthService authService, BoutiqueService boutiqueService,
                     CatalogueService catalogueService, CommandeService commandeService,
                     PaiementService paiementService, LivraisonService livraisonService,
                     SessionManager session, boolean modeDemo) {
        this.authService = authService;
        this.boutiqueService = boutiqueService;
        this.catalogueService = catalogueService;
        this.commandeService = commandeService;
        this.paiementService = paiementService;
        this.livraisonService = livraisonService;
        this.session = session;
        this.modeDemo = modeDemo;

        setTitle("Place de marché multi-vendeurs — Java Swing / MySQL");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1240, 760);
        setLocationRelativeTo(null);

        construireInterface();
        chargerCategoriesEtFacettes();
    }

    private void construireInterface() {
        setLayout(new BorderLayout());

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(COULEUR_PRIMAIRE);
        header.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));

        String titreTexte = "Place de marché multi-vendeurs" + (modeDemo ? " [MODE DÉMO HORS-LIGNE]" : " [MYSQL 8]");
        JLabel lblTitre = new JLabel(titreTexte);
        lblTitre.setForeground(Color.WHITE);
        lblTitre.setFont(new Font("SansSerif", Font.BOLD, 16));

        JPanel droiteHeader = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        droiteHeader.setOpaque(false);
        lblPanierBadge.setForeground(Color.WHITE);
        lblUtilisateur.setForeground(Color.WHITE);
        JButton btnDeconnexion = new JButton("Déconnexion");
        btnDeconnexion.addActionListener(e -> {
            authService.deconnecter();
            panierOffres.clear();
            panierQuantites.clear();
            mettreAJourEntete();
            cardLayout.show(contenuPanel, "CATALOGUE");
        });
        droiteHeader.add(lblPanierBadge);
        droiteHeader.add(lblUtilisateur);
        droiteHeader.add(btnDeconnexion);

        header.add(lblTitre, BorderLayout.WEST);
        header.add(droiteHeader, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(COULEUR_BARRE);
        sidebar.setPreferredSize(new Dimension(215, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(16, 12, 16, 12));

        ajouterBoutonNav(sidebar, "Catalogue à facettes", () -> {
            chargerCategoriesEtFacettes();
            cardLayout.show(contenuPanel, "CATALOGUE");
        });
        ajouterBoutonNav(sidebar, "Connexion / Inscription", () -> cardLayout.show(contenuPanel, "AUTH"));
        ajouterBoutonNav(sidebar, "Panier & Commandes", () -> {
            rafraichirPanier();
            rafraichirCommandesClient();
            cardLayout.show(contenuPanel, "PANIER");
        });
        ajouterBoutonNav(sidebar, "Espace Vendeur", () -> {
            if (!session.aLeRole(Role.VENDEUR)) {
                JOptionPane.showMessageDialog(this, "Connectez-vous avec un compte VENDEUR.", "Accès restreint", JOptionPane.WARNING_MESSAGE);
                cardLayout.show(contenuPanel, "AUTH");
                return;
            }
            rafraichirEspaceVendeur();
            cardLayout.show(contenuPanel, "VENDEUR");
        });
        ajouterBoutonNav(sidebar, "Espace Administrateur", () -> {
            if (!session.aLeRole(Role.ADMIN)) {
                JOptionPane.showMessageDialog(this, "Connectez-vous avec un compte ADMIN.", "Accès restreint", JOptionPane.WARNING_MESSAGE);
                cardLayout.show(contenuPanel, "AUTH");
                return;
            }
            rafraichirEspaceAdmin();
            cardLayout.show(contenuPanel, "ADMIN");
        });

        add(sidebar, BorderLayout.WEST);

        contenuPanel.add(creerPanneauCatalogue(), "CATALOGUE");
        contenuPanel.add(creerPanneauAuth(), "AUTH");
        contenuPanel.add(creerPanneauPanier(), "PANIER");
        contenuPanel.add(creerPanneauVendeur(), "VENDEUR");
        contenuPanel.add(creerPanneauAdmin(), "ADMIN");

        add(contenuPanel, BorderLayout.CENTER);
        cardLayout.show(contenuPanel, "CATALOGUE");
    }

    private void ajouterBoutonNav(JPanel sidebar, String texte, Runnable action) {
        JButton btn = new JButton(texte);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btn.setAlignmentX(LEFT_ALIGNMENT);
        btn.addActionListener(e -> action.run());
        sidebar.add(btn);
        sidebar.add(Box.createVerticalStrut(8));
    }

    // ------------------------------------------------------------------------
    // Panneau Catalogue avec recherche à facettes (Module C / EF-30)
    // ------------------------------------------------------------------------
    private JPanel creerPanneauCatalogue() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // Barre recherche & tri en haut
        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        txtRecherche = new JTextField(20);
        cbTri = new JComboBox<>(RechercheFacettes.Tri.values());
        JButton btnRechercher = new JButton("Rechercher");
        btnRechercher.addActionListener(e -> {
            pageCatalogue = 0;
            executerRechercheFacettes();
        });
        JButton btnReset = new JButton("Réinitialiser");
        btnReset.addActionListener(e -> {
            txtRecherche.setText("");
            cbCategorie.setSelectedIndex(0);
            txtPrixMin.setText("");
            txtPrixMax.setText("");
            txtMarque.setText("");
            cbEtatFiltre.setSelectedIndex(0);
            chkDisponibles.setSelected(false);
            pageCatalogue = 0;
            executerRechercheFacettes();
        });

        haut.add(new JLabel("Mot-clé :"));
        haut.add(txtRecherche);
        haut.add(new JLabel("Tri :"));
        haut.add(cbTri);
        haut.add(btnRechercher);
        haut.add(btnReset);

        // Panneau latéral de facettes (EF-30)
        JPanel facettesPanel = new JPanel();
        facettesPanel.setLayout(new BoxLayout(facettesPanel, BoxLayout.Y_AXIS));
        facettesPanel.setPreferredSize(new Dimension(250, 0));
        facettesPanel.setBorder(BorderFactory.createTitledBorder("Filtres & Facettes"));

        cbCategorie = new JComboBox<>();
        txtPrixMin = new JTextField(10);
        txtPrixMax = new JTextField(10);
        txtMarque = new JTextField(10);
        cbEtatFiltre = new JComboBox<>(new String[]{"Tous", "NEUF", "OCCASION"});
        chkDisponibles = new JCheckBox("En stock uniquement");

        facettesPanel.add(new JLabel("Catégorie :"));
        facettesPanel.add(cbCategorie);
        facettesPanel.add(Box.createVerticalStrut(6));
        facettesPanel.add(new JLabel("Prix min (FCFA) :"));
        facettesPanel.add(txtPrixMin);
        facettesPanel.add(new JLabel("Prix max (FCFA) :"));
        facettesPanel.add(txtPrixMax);
        facettesPanel.add(Box.createVerticalStrut(6));
        facettesPanel.add(new JLabel("Marque :"));
        facettesPanel.add(txtMarque);
        facettesPanel.add(new JLabel("État :"));
        facettesPanel.add(cbEtatFiltre);
        facettesPanel.add(chkDisponibles);
        facettesPanel.add(Box.createVerticalStrut(8));

        txtFacettesComptages = new JTextArea(14, 20);
        txtFacettesComptages.setEditable(false);
        txtFacettesComptages.setFont(new Font("Monospaced", Font.PLAIN, 11));
        facettesPanel.add(new JLabel("Comptages par facette :"));
        facettesPanel.add(new JScrollPane(txtFacettesComptages));

        // Tableau résultats
        modelOffres = new DefaultTableModel(
                new String[]{"Produit", "Catégorie", "Marque", "Boutique", "État", "Prix", "Stock disp.", "Note"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tableOffres = new JTable(modelOffres);
        tableOffres.setAutoCreateRowSorter(true);
        tableOffres.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Pied : pagination + ajout panier
        JPanel pied = new JPanel(new BorderLayout());
        JPanel paginationPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton btnPrec = new JButton("< Précédent");
        JButton btnSuiv = new JButton("Suivant >");
        lblPagination = new JLabel("Page 1");
        btnPrec.addActionListener(e -> {
            if (pageCatalogue > 0) {
                pageCatalogue--;
                executerRechercheFacettes();
            }
        });
        btnSuiv.addActionListener(e -> {
            if ((long) (pageCatalogue + 1) * 15 < totalCatalogue) {
                pageCatalogue++;
                executerRechercheFacettes();
            }
        });
        paginationPanel.add(btnPrec);
        paginationPanel.add(lblPagination);
        paginationPanel.add(btnSuiv);

        JPanel panierAjout = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JTextField txtQte = new JTextField("1", 4);
        JButton btnAjouter = new JButton("Ajouter au panier");
        btnAjouter.addActionListener(e -> ajouterOffreSelectionneeAuPanier(txtQte.getText()));
        panierAjout.add(new JLabel("Qté :"));
        panierAjout.add(txtQte);
        panierAjout.add(btnAjouter);

        pied.add(paginationPanel, BorderLayout.WEST);
        pied.add(panierAjout, BorderLayout.EAST);

        panel.add(haut, BorderLayout.NORTH);
        panel.add(facettesPanel, BorderLayout.WEST);
        panel.add(new JScrollPane(tableOffres), BorderLayout.CENTER);
        panel.add(pied, BorderLayout.SOUTH);
        return panel;
    }

    // ------------------------------------------------------------------------
    // Panneau Connexion / Inscription
    // ------------------------------------------------------------------------
    private JPanel creerPanneauAuth() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 8, 5, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField txtEmailLogin = new JTextField("client@placemarche.sn", 22);
        JPasswordField txtMdpLogin = new JPasswordField("Passer123!", 22);
        JButton btnConnexion = new JButton("Se connecter");
        JLabel lblErrLogin = new JLabel(" ");
        lblErrLogin.setForeground(Color.RED);

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        JLabel t1 = new JLabel("Connexion (comptes démo : client@ / vendeur1@ / vendeur2@ / admin@placemarche.sn — mdp: Passer123!)");
        t1.setFont(new Font("SansSerif", Font.BOLD, 12));
        panel.add(t1, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 1; gbc.gridx = 0; panel.add(new JLabel("E-mail :"), gbc);
        gbc.gridx = 1; panel.add(txtEmailLogin, gbc);
        gbc.gridy = 2; gbc.gridx = 0; panel.add(new JLabel("Mot de passe :"), gbc);
        gbc.gridx = 1; panel.add(txtMdpLogin, gbc);
        gbc.gridy = 3; gbc.gridx = 1; panel.add(btnConnexion, gbc);
        gbc.gridy = 4; gbc.gridx = 1; panel.add(lblErrLogin, gbc);

        btnConnexion.addActionListener(e -> {
            lblErrLogin.setText(" ");
            try {
                Utilisateur u = authService.connecter(txtEmailLogin.getText(), new String(txtMdpLogin.getPassword()));
                mettreAJourEntete();
                JOptionPane.showMessageDialog(this, "Bienvenue " + u.getNom() + " (" + u.getRole() + ")");
                cardLayout.show(contenuPanel, "CATALOGUE");
            } catch (Exception ex) {
                lblErrLogin.setText(ex.getMessage());
            }
        });

        JTextField txtNom = new JTextField(22);
        JTextField txtEmailIns = new JTextField(22);
        JPasswordField txtMdpIns = new JPasswordField(22);
        JTextField txtTel = new JTextField(22);
        JComboBox<Role> cbRole = new JComboBox<>(new Role[]{Role.CLIENT, Role.VENDEUR});
        JButton btnInscrire = new JButton("Créer un compte");
        JLabel lblErrIns = new JLabel(" ");
        lblErrIns.setForeground(Color.RED);

        gbc.gridy = 5; gbc.gridx = 0; gbc.gridwidth = 2;
        JLabel t2 = new JLabel("Inscription rapide");
        t2.setFont(new Font("SansSerif", Font.BOLD, 12));
        panel.add(t2, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 6; gbc.gridx = 0; panel.add(new JLabel("Nom complet :"), gbc);
        gbc.gridx = 1; panel.add(txtNom, gbc);
        gbc.gridy = 7; gbc.gridx = 0; panel.add(new JLabel("E-mail :"), gbc);
        gbc.gridx = 1; panel.add(txtEmailIns, gbc);
        gbc.gridy = 8; gbc.gridx = 0; panel.add(new JLabel("Mot de passe (min 6) :"), gbc);
        gbc.gridx = 1; panel.add(txtMdpIns, gbc);
        gbc.gridy = 9; gbc.gridx = 0; panel.add(new JLabel("Téléphone :"), gbc);
        gbc.gridx = 1; panel.add(txtTel, gbc);
        gbc.gridy = 10; gbc.gridx = 0; panel.add(new JLabel("Rôle :"), gbc);
        gbc.gridx = 1; panel.add(cbRole, gbc);
        gbc.gridy = 11; gbc.gridx = 1; panel.add(btnInscrire, gbc);
        gbc.gridy = 12; gbc.gridx = 1; panel.add(lblErrIns, gbc);

        btnInscrire.addActionListener(e -> {
            lblErrIns.setText(" ");
            try {
                Utilisateur u = authService.inscrire(
                        txtNom.getText(), txtEmailIns.getText(),
                        new String(txtMdpIns.getPassword()), txtTel.getText(),
                        (Role) cbRole.getSelectedItem());
                JOptionPane.showMessageDialog(this, "Compte créé pour " + u.getEmail() + ". Vous pouvez vous connecter.");
            } catch (Exception ex) {
                lblErrIns.setText(ex.getMessage());
            }
        });

        return panel;
    }

    // ------------------------------------------------------------------------
    // Panneau Panier & Commandes Client (EF-16..EF-21, EF-24, EF-27, EF-28, EF-32)
    // ------------------------------------------------------------------------
    private JPanel creerPanneauPanier() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        modelPanier = new DefaultTableModel(new String[]{"Offre #", "Produit", "Boutique", "Prix unit.", "Quantité", "Sous-total"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tablePanier = new JTable(modelPanier);
        tablePanier.setPreferredScrollableViewportSize(new Dimension(700, 140));

        JPanel barrePanier = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        cbAdresses = new JComboBox<>();
        JButton btnNouvelleAdresse = new JButton("+ Adresse");
        btnNouvelleAdresse.addActionListener(e -> creerAdresseRapide());
        lblTotalPanier = new JLabel("Total : 0 FCFA");
        lblTotalPanier.setFont(new Font("SansSerif", Font.BOLD, 13));
        JButton btnModifierQte = new JButton("Modifier qté");
        btnModifierQte.addActionListener(e -> {
            int row = tablePanier.getSelectedRow();
            if (row < 0) return;
            Long offreId = (Long) modelPanier.getValueAt(row, 0);
            Offre o = panierOffres.get(offreId);
            String val = JOptionPane.showInputDialog(this, "Nouvelle quantité :", panierQuantites.get(offreId));
            if (val == null || val.isBlank()) return;
            try {
                int qte = Integer.parseInt(val.trim());
                if (qte <= 0) throw new NumberFormatException();
                if (qte > o.getStockDisponible()) {
                    JOptionPane.showMessageDialog(this, "Stock disponible insuffisant (" + o.getStockDisponible() + ") (RG-04).",
                            "Stock insuffisant", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                panierQuantites.put(offreId, qte);
                rafraichirPanier();
                mettreAJourEntete();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Quantité invalide.", "Saisie", JOptionPane.ERROR_MESSAGE);
            }
        });
        JButton btnRetirer = new JButton("Retirer ligne");
        btnRetirer.addActionListener(e -> {
            int row = tablePanier.getSelectedRow();
            if (row < 0) return;
            Long offreId = (Long) modelPanier.getValueAt(row, 0);
            panierOffres.remove(offreId);
            panierQuantites.remove(offreId);
            rafraichirPanier();
            mettreAJourEntete();
        });
        JButton btnValiderCmd = new JButton("Valider la commande");
        btnValiderCmd.addActionListener(e -> validerCommande());

        barrePanier.add(new JLabel("Adresse :"));
        barrePanier.add(cbAdresses);
        barrePanier.add(btnNouvelleAdresse);
        barrePanier.add(lblTotalPanier);
        barrePanier.add(btnModifierQte);
        barrePanier.add(btnRetirer);
        barrePanier.add(btnValiderCmd);

        JPanel haut = new JPanel(new BorderLayout());
        haut.add(new JScrollPane(tablePanier), BorderLayout.CENTER);
        haut.add(barrePanier, BorderLayout.SOUTH);

        modelCommandes = new DefaultTableModel(new String[]{"Référence", "Date", "Montant", "Statut", "Sous-commandes"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tableCommandes = new JTable(modelCommandes);

        JPanel actionsCmd = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        JButton btnPayer = new JButton("Payer (Mode Test)");
        JButton btnAnnuler = new JButton("Annuler commande");
        JButton btnSuivi = new JButton("Suivi colis");
        JButton btnAvis = new JButton("Laisser un avis");
        JButton btnFacture = new JButton("Aperçu Facture / PDF");

        btnPayer.addActionListener(e -> payerCommandeSelectionnee());
        btnAnnuler.addActionListener(e -> annulerCommandeSelectionnee());
        btnSuivi.addActionListener(e -> consulterSuiviCommandeSelectionnee());
        btnAvis.addActionListener(e -> laisserAvisCommandeSelectionnee());
        btnFacture.addActionListener(e -> imprimerFactureSelectionnee());

        actionsCmd.add(btnPayer);
        actionsCmd.add(btnAnnuler);
        actionsCmd.add(btnSuivi);
        actionsCmd.add(btnAvis);
        actionsCmd.add(btnFacture);

        JPanel bas = new JPanel(new BorderLayout());
        bas.setBorder(BorderFactory.createTitledBorder("Mes commandes"));
        bas.add(new JScrollPane(tableCommandes), BorderLayout.CENTER);
        bas.add(actionsCmd, BorderLayout.SOUTH);

        panel.add(haut, BorderLayout.NORTH);
        panel.add(bas, BorderLayout.CENTER);
        return panel;
    }

    // ------------------------------------------------------------------------
    // Panneau Espace Vendeur (Tableau de bord, Offres, Sous-commandes, Impression)
    // ------------------------------------------------------------------------
    private JPanel creerPanneauVendeur() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel haut = new JPanel(new BorderLayout());
        lblDashboardVendeur = new JLabel("Tableau de bord vendeur");
        lblDashboardVendeur.setFont(new Font("SansSerif", Font.BOLD, 13));
        JPanel btnsBoutique = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton btnOuvrirBoutique = new JButton("Ouvrir boutique");
        btnOuvrirBoutique.addActionListener(e -> demanderOuvertureBoutique());
        JButton btnReleve = new JButton("Relevé & Impression");
        btnReleve.addActionListener(e -> afficherReleveVendeur());
        btnsBoutique.add(btnOuvrirBoutique);
        btnsBoutique.add(btnReleve);
        haut.add(lblDashboardVendeur, BorderLayout.WEST);
        haut.add(btnsBoutique, BorderLayout.EAST);

        JTabbedPane onglets = new JTabbedPane();

        // Onglet 1 : Mes offres & stocks
        JPanel tabOffres = new JPanel(new BorderLayout(6, 6));
        modelOffresVendeur = new DefaultTableModel(new String[]{"ID", "Produit", "État", "Prix", "Stock phys.", "Réservé", "Seuil", "Active"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tableOffresVendeur = new JTable(modelOffresVendeur);

        JPanel formOffre = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        cbProduitsVendeur = new JComboBox<>();
        JTextField txtPrix = new JTextField("15000", 7);
        JComboBox<EtatProduit> cbEtat = new JComboBox<>(EtatProduit.values());
        JTextField txtStock = new JTextField("10", 4);
        JButton btnPublier = new JButton("Publier offre");
        JButton btnToggle = new JButton("Activer / Désactiver");
        JButton btnAjuster = new JButton("Ajuster stock (+/-)");

        btnPublier.addActionListener(e -> {
            try {
                Produit prod = (Produit) cbProduitsVendeur.getSelectedItem();
                if (prod == null) return;
                catalogueService.publierOffre(prod.getId(), new BigDecimal(txtPrix.getText().trim()),
                        (EtatProduit) cbEtat.getSelectedItem(), Integer.parseInt(txtStock.getText().trim()), 3);
                rafraichirEspaceVendeur();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
            }
        });
        btnToggle.addActionListener(e -> {
            int row = tableOffresVendeur.getSelectedRow();
            if (row < 0) return;
            Offre o = offresVendeurAffichees.get(row);
            catalogueService.activerOuDesactiverOffre(o.getId(), !o.isActive());
            rafraichirEspaceVendeur();
        });
        btnAjuster.addActionListener(e -> {
            int row = tableOffresVendeur.getSelectedRow();
            if (row < 0) return;
            Offre o = offresVendeurAffichees.get(row);
            String val = JOptionPane.showInputDialog(this, "Delta de stock (ex: +5 ou -2) :");
            if (val == null || val.isBlank()) return;
            try {
                catalogueService.ajusterStock(o.getId(), Integer.parseInt(val.trim()), "Ajustement manuel");
                rafraichirEspaceVendeur();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur stock", JOptionPane.ERROR_MESSAGE);
            }
        });

        formOffre.add(new JLabel("Produit:"));
        formOffre.add(cbProduitsVendeur);
        formOffre.add(new JLabel("Prix:"));
        formOffre.add(txtPrix);
        formOffre.add(cbEtat);
        formOffre.add(new JLabel("Stock:"));
        formOffre.add(txtStock);
        formOffre.add(btnPublier);
        formOffre.add(btnToggle);
        formOffre.add(btnAjuster);

        tabOffres.add(new JScrollPane(tableOffresVendeur), BorderLayout.CENTER);
        tabOffres.add(formOffre, BorderLayout.SOUTH);

        // Onglet 2 : Sous-commandes & Expéditions
        JPanel tabSc = new JPanel(new BorderLayout(6, 6));
        modelSousCommandesVendeur = new DefaultTableModel(
                new String[]{"ID", "Numéro", "Sous-total", "Commission", "Net vendeur", "Statut", "Date"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tableSousCommandesVendeur = new JTable(modelSousCommandesVendeur);

        JPanel actionsSc = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton btnPreparer = new JButton("Marquer EN_PREPARATION");
        JButton btnExpedier = new JButton("Expédier (Transporteur)");
        JButton btnSimulerLiv = new JButton("Simuler livraison (LIVREE)");
        JButton btnBonPrep = new JButton("Bon de préparation (PDF)");
        JButton btnEtiquette = new JButton("Étiquette expédition (PDF)");

        btnPreparer.addActionListener(e -> {
            SousCommande sc = selectionnerSousCommandeVendeur();
            if (sc == null) return;
            try {
                livraisonService.passerEnPreparation(sc.getId());
                rafraichirEspaceVendeur();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Transition refusée", JOptionPane.ERROR_MESSAGE);
            }
        });
        btnExpedier.addActionListener(e -> {
            SousCommande sc = selectionnerSousCommandeVendeur();
            if (sc == null) return;
            String transp = JOptionPane.showInputDialog(this, "Nom du transporteur :", "ChronoPost SN");
            if (transp == null || transp.isBlank()) return;
            try {
                Expedition exp = livraisonService.expedierSousCommande(sc.getId(), transp);
                rafraichirEspaceVendeur();
                JOptionPane.showMessageDialog(this, "Expédition créée : " + exp.getNumeroSuivi());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur expédition", JOptionPane.ERROR_MESSAGE);
            }
        });
        btnSimulerLiv.addActionListener(e -> {
            SousCommande sc = selectionnerSousCommandeVendeur();
            if (sc == null) return;
            try {
                livraisonService.simulerLivraisonComplete(sc.getId());
                rafraichirEspaceVendeur();
                JOptionPane.showMessageDialog(this, "Suivi mis à jour jusqu'à LIVREE (RG-12/RG-13).");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur livraison", JOptionPane.ERROR_MESSAGE);
            }
        });
        btnBonPrep.addActionListener(e -> {
            SousCommande sc = selectionnerSousCommandeVendeur();
            if (sc == null) return;
            String nomB = boutiqueService.trouverMaBoutique().map(Boutique::getNom).orElse("Boutique");
            DocumentImpression.bonPreparation(sc, nomB).afficherApercu(this);
        });
        btnEtiquette.addActionListener(e -> {
            SousCommande sc = selectionnerSousCommandeVendeur();
            if (sc == null) return;
            var exp = livraisonService.consulterSuivi(sc.getId());
            if (exp.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Expédiez d'abord cette sous-commande.");
                return;
            }
            String nomB = boutiqueService.trouverMaBoutique().map(Boutique::getNom).orElse("Boutique");
            DocumentImpression.etiquetteExpedition(sc, exp.get(), nomB).afficherApercu(this);
        });

        actionsSc.add(btnPreparer);
        actionsSc.add(btnExpedier);
        actionsSc.add(btnSimulerLiv);
        actionsSc.add(btnBonPrep);
        actionsSc.add(btnEtiquette);

        tabSc.add(new JScrollPane(tableSousCommandesVendeur), BorderLayout.CENTER);
        tabSc.add(actionsSc, BorderLayout.SOUTH);

        onglets.addTab("Offres & Stocks", tabOffres);
        onglets.addTab("Sous-commandes & Expéditions", tabSc);

        panel.add(haut, BorderLayout.NORTH);
        panel.add(onglets, BorderLayout.CENTER);
        return panel;
    }

    // ------------------------------------------------------------------------
    // Panneau Administrateur (Modération, Catégories, Commissions perçues)
    // ------------------------------------------------------------------------
    private JPanel creerPanneauAdmin() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        lblDashboardAdmin = new JLabel("Tableau de bord administrateur");
        lblDashboardAdmin.setFont(new Font("SansSerif", Font.BOLD, 13));

        modelBoutiquesAdmin = new DefaultTableModel(new String[]{"ID", "Nom", "Statut", "Reversement", "Commission"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tableAdmin = new JTable(modelBoutiquesAdmin);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        JButton btnNouvelleCat = new JButton("+ Catégorie");
        JButton btnValider = new JButton("Valider / Réactiver");
        JButton btnSuspendre = new JButton("Suspendre");

        btnNouvelleCat.addActionListener(e -> {
            String nom = JOptionPane.showInputDialog(this, "Nom de la catégorie :");
            if (nom == null || nom.isBlank()) return;
            String tauxStr = JOptionPane.showInputDialog(this, "Taux commission (ex: 0.10, vide=défaut) :");
            BigDecimal taux = (tauxStr == null || tauxStr.isBlank()) ? null : new BigDecimal(tauxStr.trim());
            catalogueService.creerCategorie(null, nom, taux);
            JOptionPane.showMessageDialog(this, "Catégorie créée.");
        });

        btnValider.addActionListener(e -> {
            int row = tableAdmin.getSelectedRow();
            if (row < 0) return;
            Long id = (Long) modelBoutiquesAdmin.getValueAt(tableAdmin.convertRowIndexToModel(row), 0);
            boutiqueService.validerBoutique(id);
            rafraichirEspaceAdmin();
        });

        btnSuspendre.addActionListener(e -> {
            int row = tableAdmin.getSelectedRow();
            if (row < 0) return;
            Long id = (Long) modelBoutiquesAdmin.getValueAt(tableAdmin.convertRowIndexToModel(row), 0);
            int confirm = JOptionPane.showConfirmDialog(this,
                    "Suspendre cette boutique désactivera toutes ses offres (RG-01). Continuer ?",
                    "Confirmation requise", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                boutiqueService.suspendreBoutique(id);
                rafraichirEspaceAdmin();
            }
        });

        actions.add(btnNouvelleCat);
        actions.add(btnValider);
        actions.add(btnSuspendre);

        panel.add(lblDashboardAdmin, BorderLayout.NORTH);
        panel.add(new JScrollPane(tableAdmin), BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    // ------------------------------------------------------------------------
    // Logique d'interaction hors EDT (SwingWorker)
    // ------------------------------------------------------------------------
    private void chargerCategoriesEtFacettes() {
        new SwingWorker<List<Categorie>, Void>() {
            @Override protected List<Categorie> doInBackground() { return catalogueService.listerCategories(); }
            @Override protected void done() {
                try {
                    cbCategorie.removeAllItems();
                    cbCategorie.addItem(new Categorie(null, null, "Toutes les catégories", null));
                    for (Categorie c : get()) {
                        cbCategorie.addItem(c);
                    }
                    executerRechercheFacettes();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainFrame.this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void executerRechercheFacettes() {
        RechercheFacettes.Critere critere = new RechercheFacettes.Critere();
        critere.setMotCle(txtRecherche.getText());
        Categorie cat = (Categorie) cbCategorie.getSelectedItem();
        if (cat != null) critere.setCategorieId(cat.getId());
        try {
            if (!txtPrixMin.getText().isBlank()) critere.setPrixMin(new BigDecimal(txtPrixMin.getText().trim()));
            if (!txtPrixMax.getText().isBlank()) critere.setPrixMax(new BigDecimal(txtPrixMax.getText().trim()));
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Bornes de prix invalides.", "Saisie", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!txtMarque.getText().isBlank()) critere.setMarque(txtMarque.getText().trim());
        String etatSel = (String) cbEtatFiltre.getSelectedItem();
        if (etatSel != null && !"Tous".equals(etatSel)) critere.setEtat(EtatProduit.valueOf(etatSel));
        critere.setUniquementDisponibles(chkDisponibles.isSelected());
        critere.setTri((RechercheFacettes.Tri) cbTri.getSelectedItem());
        critere.setPage(pageCatalogue);
        critere.setTaillePage(15);

        new SwingWorker<RechercheFacettes.Resultat, Void>() {
            @Override protected RechercheFacettes.Resultat doInBackground() {
                return catalogueService.rechercherAvecFacettes(critere);
            }

            @Override protected void done() {
                try {
                    RechercheFacettes.Resultat res = get();
                    offresAffichees = res.getOffres();
                    totalCatalogue = res.getTotalResultats();
                    modelOffres.setRowCount(0);
                    for (Offre o : offresAffichees) {
                        modelOffres.addRow(new Object[]{
                                o.getNomProduit(), o.getCategorieNom(), o.getMarqueProduit(),
                                o.getNomBoutique(), o.getEtat(), FormatUtil.formaterMontant(o.getPrix()),
                                o.getStockDisponible(), o.getNoteMoyenne() > 0 ? String.format("%.1f/5", o.getNoteMoyenne()) : "-"
                        });
                    }
                    lblPagination.setText("Page " + (pageCatalogue + 1) + " (" + totalCatalogue + " résultat(s))");

                    StringBuilder sb = new StringBuilder();
                    sb.append("Catégories:\n");
                    res.getFacetteCategories().forEach((k, v) -> sb.append("  ").append(k).append(" (").append(v).append(")\n"));
                    sb.append("\nMarques:\n");
                    res.getFacetteMarques().forEach((k, v) -> sb.append("  ").append(k).append(" (").append(v).append(")\n"));
                    sb.append("\nBoutiques:\n");
                    res.getFacetteBoutiques().forEach((k, v) -> sb.append("  ").append(k).append(" (").append(v).append(")\n"));
                    sb.append("\nÉtat:\n");
                    res.getFacetteEtats().forEach((k, v) -> sb.append("  ").append(k).append(" (").append(v).append(")\n"));
                    txtFacettesComptages.setText(sb.toString());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainFrame.this, ex.getMessage(), "Erreur recherche", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void ajouterOffreSelectionneeAuPanier(String qteStr) {
        int row = tableOffres.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez une offre dans le tableau.");
            return;
        }
        int qte;
        try {
            qte = Integer.parseInt(qteStr.trim());
            if (qte <= 0) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Quantité invalide.", "Saisie", JOptionPane.ERROR_MESSAGE);
            return;
        }
        Offre offre = offresAffichees.get(tableOffres.convertRowIndexToModel(row));
        int qteTotale = panierQuantites.getOrDefault(offre.getId(), 0) + qte;
        if (qteTotale > offre.getStockDisponible()) {
            JOptionPane.showMessageDialog(this, "Stock disponible insuffisant (" + offre.getStockDisponible() + ") (RG-04).",
                    "Stock insuffisant", JOptionPane.WARNING_MESSAGE);
            return;
        }
        panierOffres.put(offre.getId(), offre);
        panierQuantites.put(offre.getId(), qteTotale);
        mettreAJourEntete();
        JOptionPane.showMessageDialog(this, "Article ajouté au panier.");
    }

    private void rafraichirPanier() {
        modelPanier.setRowCount(0);
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> e : panierQuantites.entrySet()) {
            Offre o = panierOffres.get(e.getKey());
            int qte = e.getValue();
            BigDecimal st = o.getPrix().multiply(BigDecimal.valueOf(qte));
            total = total.add(st);
            modelPanier.addRow(new Object[]{
                    o.getId(), o.getNomProduit(), o.getNomBoutique(),
                    FormatUtil.formaterMontant(o.getPrix()), qte, FormatUtil.formaterMontant(st)
            });
        }
        lblTotalPanier.setText("Total : " + FormatUtil.formaterMontant(total));
        cbAdresses.removeAllItems();
        if (session.estConnecte()) {
            for (Adresse a : authService.listerMesAdresses()) cbAdresses.addItem(a);
        }
    }

    private void creerAdresseRapide() {
        if (!session.estConnecte()) {
            JOptionPane.showMessageDialog(this, "Veuillez d'abord vous connecter.");
            return;
        }
        String rue = JOptionPane.showInputDialog(this, "Rue / Quartier :");
        if (rue == null || rue.isBlank()) return;
        String ville = JOptionPane.showInputDialog(this, "Ville :", "Dakar");
        if (ville == null || ville.isBlank()) return;
        authService.ajouterAdresse("Livraison", rue, ville, "Sénégal", true);
        rafraichirPanier();
    }

    private void validerCommande() {
        if (!session.aLeRole(Role.CLIENT)) {
            JOptionPane.showMessageDialog(this, "Connectez-vous avec un compte CLIENT.");
            cardLayout.show(contenuPanel, "AUTH");
            return;
        }
        Adresse adr = (Adresse) cbAdresses.getSelectedItem();
        if (adr == null || panierQuantites.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Panier vide ou adresse manquante.");
            return;
        }
        List<PanierItem> items = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : panierQuantites.entrySet()) {
            items.add(new PanierItem(session.getUtilisateurConnecte().getId(), e.getKey(), e.getValue()));
        }

        new SwingWorker<Commande, Void>() {
            @Override protected Commande doInBackground() { return commandeService.passerCommande(adr.getId(), items); }
            @Override protected void done() {
                try {
                    Commande cmd = get();
                    panierOffres.clear();
                    panierQuantites.clear();
                    mettreAJourEntete();
                    rafraichirPanier();
                    rafraichirCommandesClient();
                    JOptionPane.showMessageDialog(MainFrame.this,
                            "Commande créée : " + cmd.getReference() + " (" + cmd.getSousCommandes().size() + " sous-commande(s)).\n" +
                            "Vous pouvez maintenant la payer dans l'historique ci-dessous.");
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(MainFrame.this, cause.getMessage(), "Erreur commande", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private Commande selectionnerCommandeClient() {
        int row = tableCommandes.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez une commande dans la liste.");
            return null;
        }
        return commandesClientAffichees.get(row);
    }

    private void payerCommandeSelectionnee() {
        Commande cmd = selectionnerCommandeClient();
        if (cmd == null) return;
        try {
            Paiement p = paiementService.payerCommande(cmd.getId(), "PayDunya Test");
            rafraichirCommandesClient();
            JOptionPane.showMessageDialog(this,
                    "Paiement " + p.getStatut() + " — Référence : " + p.getReferenceTransaction());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur paiement", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void annulerCommandeSelectionnee() {
        Commande cmd = selectionnerCommandeClient();
        if (cmd == null) return;
        int rep = JOptionPane.showConfirmDialog(this,
                "Annuler la commande " + cmd.getReference() + " ?", "Confirmation", JOptionPane.YES_NO_OPTION);
        if (rep != JOptionPane.YES_OPTION) return;
        try {
            commandeService.annulerCommande(cmd.getId());
            rafraichirCommandesClient();
            JOptionPane.showMessageDialog(this, "Commande annulée (stock libéré / remboursement déclenché).");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Annulation impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void consulterSuiviCommandeSelectionnee() {
        Commande cmd = selectionnerCommandeClient();
        if (cmd == null) return;
        StringBuilder sb = new StringBuilder("Suivi de la commande " + cmd.getReference() + " :\n");
        for (SousCommande sc : cmd.getSousCommandes()) {
            sb.append("\n• ").append(sc.getNumero()).append(" [").append(sc.getStatut()).append("]\n");
            var opt = livraisonService.consulterSuivi(sc.getId());
            if (opt.isEmpty()) {
                sb.append("   Pas encore expédiée.\n");
            } else {
                Expedition exp = opt.get();
                sb.append("   Transporteur : ").append(exp.getTransporteur())
                  .append(" | Suivi : ").append(exp.getNumeroSuivi()).append("\n");
                for (EvenementSuivi evt : exp.getEvenements()) {
                    sb.append("   - ").append(FormatUtil.formaterDate(evt.getDateEvenement()))
                      .append(" : ").append(evt.getStatut()).append(" (").append(evt.getLieu()).append(")\n");
                }
            }
        }
        JOptionPane.showMessageDialog(this, sb.toString(), "Suivi des colis (EF-27)", JOptionPane.INFORMATION_MESSAGE);
    }

    private void laisserAvisCommandeSelectionnee() {
        Commande cmd = selectionnerCommandeClient();
        if (cmd == null) return;
        for (SousCommande sc : cmd.getSousCommandes()) {
            if (sc.getStatut() == StatutSousCommande.LIVREE && !sc.getLignes().isEmpty()) {
                LigneCommande lc = sc.getLignes().get(0);
                String noteStr = JOptionPane.showInputDialog(this, "Note (1 à 5) pour offre #" + lc.getOffreId() + " :", "5");
                if (noteStr == null) return;
                String comm = JOptionPane.showInputDialog(this, "Commentaire :", "Très bon produit !");
                try {
                    livraisonService.laisserAvis(sc.getId(), lc.getId(), Integer.parseInt(noteStr.trim()), comm);
                    JOptionPane.showMessageDialog(this, "Avis enregistré !");
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur avis", JOptionPane.ERROR_MESSAGE);
                }
                return;
            }
        }
        JOptionPane.showMessageDialog(this, "Aucune sous-commande LIVREE trouvée pour cette commande (RG-14).");
    }

    private void imprimerFactureSelectionnee() {
        Commande cmd = selectionnerCommandeClient();
        if (cmd == null) return;
        String nomClient = session.getUtilisateurConnecte() != null ? session.getUtilisateurConnecte().getNom() : "Client";
        DocumentImpression.factureClient(cmd, nomClient).afficherApercu(this);
    }

    private void rafraichirCommandesClient() {
        modelCommandes.setRowCount(0);
        commandesClientAffichees = new ArrayList<>();
        if (!session.aLeRole(Role.CLIENT)) return;
        commandesClientAffichees = commandeService.listerMesCommandes(20, 0);
        for (Commande c : commandesClientAffichees) {
            modelCommandes.addRow(new Object[]{
                    c.getReference(), FormatUtil.formaterDate(c.getDateCreation()),
                    FormatUtil.formaterMontant(c.getMontantTotal()), c.getStatut(),
                    c.getSousCommandes().size() + " vendeur(s)"
            });
        }
    }

    private void demanderOuvertureBoutique() {
        String nom = JOptionPane.showInputDialog(this, "Nom de votre boutique :");
        if (nom == null || nom.isBlank()) return;
        String coord = JOptionPane.showInputDialog(this, "Coordonnées reversement :");
        if (coord == null || coord.isBlank()) return;
        try {
            boutiqueService.demanderOuverture(nom, "Boutique partenaire", coord);
            rafraichirEspaceVendeur();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void afficherReleveVendeur() {
        try {
            ReleveVendeur releve = paiementService.genererReleveVendeur(
                    LocalDateTime.now().minusDays(30), LocalDateTime.now().plusDays(1));
            DocumentImpression.releveVendeur(releve).afficherApercu(this);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur relevé", JOptionPane.ERROR_MESSAGE);
        }
    }

    private SousCommande selectionnerSousCommandeVendeur() {
        int row = tableSousCommandesVendeur.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez une sous-commande.");
            return null;
        }
        return sousCommandesVendeurAffichees.get(row);
    }

    private void rafraichirEspaceVendeur() {
        cbProduitsVendeur.removeAllItems();
        for (Produit p : catalogueService.listerProduits(null, null, 50, 0)) {
            cbProduitsVendeur.addItem(p);
        }
        modelOffresVendeur.setRowCount(0);
        modelSousCommandesVendeur.setRowCount(0);
        offresVendeurAffichees = new ArrayList<>();
        sousCommandesVendeurAffichees = new ArrayList<>();

        var opt = boutiqueService.trouverMaBoutique();
        if (opt.isEmpty()) {
            lblDashboardVendeur.setText("Aucune boutique créée.");
            return;
        }
        Boutique b = opt.get();
        offresVendeurAffichees = catalogueService.listerMesOffres(50, 0);
        for (Offre o : offresVendeurAffichees) {
            modelOffresVendeur.addRow(new Object[]{
                    o.getId(), o.getNomProduit(), o.getEtat(),
                    FormatUtil.formaterMontant(o.getPrix()),
                    o.getStockPhysique(), o.getStockReserve(), o.getSeuilAlerte(), o.isActive()
            });
        }

        sousCommandesVendeurAffichees = commandeService.listerSousCommandesBoutique(b.getId(), 50, 0);
        long aTraiter = sousCommandesVendeurAffichees.stream()
                .filter(sc -> sc.getStatut() == StatutSousCommande.PAYEE || sc.getStatut() == StatutSousCommande.EN_PREPARATION)
                .count();
        for (SousCommande sc : sousCommandesVendeurAffichees) {
            modelSousCommandesVendeur.addRow(new Object[]{
                    sc.getId(), sc.getNumero(), FormatUtil.formaterMontant(sc.getSousTotal()),
                    FormatUtil.formaterMontant(sc.getTotalCommission()), FormatUtil.formaterMontant(sc.getNetVendeur()),
                    sc.getStatut(), FormatUtil.formaterDate(sc.getDateCreation())
            });
        }
        long sousSeuil = offresVendeurAffichees.stream().filter(Offre::estSousSeuilAlerte).count();
        ReleveVendeur releve = paiementService.genererReleveVendeur(LocalDateTime.now().minusDays(30), LocalDateTime.now().plusDays(1));
        lblDashboardVendeur.setText(String.format(
                "Boutique : %s [%s]  |  À traiter : %d  |  Sous seuil : %d  |  CA 30j : %s",
                b.getNom(), b.getStatut(), aTraiter, sousSeuil, FormatUtil.formaterMontant(releve.getChiffreAffairesBrut())));
    }

    private void rafraichirEspaceAdmin() {
        modelBoutiquesAdmin.setRowCount(0);
        List<Boutique> boutiques = boutiqueService.listerBoutiques(50, 0);
        long enAttente = boutiques.stream().filter(b -> b.getStatut() == StatutBoutique.EN_ATTENTE).count();
        for (Boutique b : boutiques) {
            modelBoutiquesAdmin.addRow(new Object[]{
                    b.getId(), b.getNom(), b.getStatut(), b.getCoordonneesReversement(),
                    b.getTauxCommission() != null ? b.getTauxCommission() : "Défaut"
            });
        }
        BigDecimal commissions = paiementService.calculerTotalCommissionsPlateforme();
        lblDashboardAdmin.setText(String.format(
                "Tableau de bord Admin  |  Boutiques à valider : %d  |  Commissions perçues : %s",
                enAttente, FormatUtil.formaterMontant(commissions)));
    }

    private void mettreAJourEntete() {
        Utilisateur u = session.getUtilisateurConnecte();
        lblUtilisateur.setText(u == null ? "Visiteur (non connecté)" : u.getNom() + " [" + u.getRole() + "]");
        int totalArticles = panierQuantites.values().stream().mapToInt(Integer::intValue).sum();
        lblPanierBadge.setText("Panier : " + totalArticles);
    }
}
