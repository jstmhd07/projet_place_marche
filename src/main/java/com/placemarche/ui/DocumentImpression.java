package com.placemarche.ui;

import com.placemarche.modele.Commande;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.ReleveVendeur;
import com.placemarche.modele.SousCommande;
import com.placemarche.util.FormatUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Génération et aperçu avant impression des documents commerciaux (EF-32, EF-33)
 * via java.awt.print (compatible Microsoft Print to PDF / CUPS-PDF).
 */
public class DocumentImpression implements Printable {
    private final String titreDocument;
    private final String numero;
    private final String dateEmission;
    private final List<String> enteteInfos;
    private final List<String[]> lignesTableau;
    private final String[] colonnes;
    private final List<String> totaux;

    public DocumentImpression(String titreDocument, String numero, String dateEmission,
                              List<String> enteteInfos, String[] colonnes,
                              List<String[]> lignesTableau, List<String> totaux) {
        this.titreDocument = titreDocument;
        this.numero = numero;
        this.dateEmission = dateEmission;
        this.enteteInfos = enteteInfos;
        this.colonnes = colonnes;
        this.lignesTableau = lignesTableau;
        this.totaux = totaux;
    }

    public static DocumentImpression factureClient(Commande cmd, String nomClient) {
        List<String> infos = List.of(
                "Client : " + nomClient,
                "Statut commande : " + cmd.getStatut(),
                "Sous-commandes vendeurs : " + cmd.getSousCommandes().size()
        );
        String[] cols = {"Sous-commande / Offre", "Qté", "Prix Unit.", "Total"};
        List<String[]> rows = new ArrayList<>();
        for (SousCommande sc : cmd.getSousCommandes()) {
            for (LigneCommande lc : sc.getLignes()) {
                rows.add(new String[]{
                        sc.getNumero() + " (Offre #" + lc.getOffreId() + ")",
                        String.valueOf(lc.getQuantite()),
                        FormatUtil.formaterMontant(lc.getPrixUnitaireFige()),
                        FormatUtil.formaterMontant(lc.getSousTotalLigne())
                });
            }
        }
        List<String> totaux = List.of("TOTAL TTC : " + FormatUtil.formaterMontant(cmd.getMontantTotal()));
        return new DocumentImpression("FACTURE CLIENT", cmd.getReference(),
                FormatUtil.formaterDate(cmd.getDateCreation()), infos, cols, rows, totaux);
    }

    public static DocumentImpression bonPreparation(SousCommande sc, String nomBoutique) {
        List<String> infos = List.of(
                "Boutique : " + nomBoutique,
                "Commande parente #" + sc.getCommandeId(),
                "Statut : " + sc.getStatut()
        );
        String[] cols = {"Offre #", "Quantité à préparer", "Prix unitaire", "Sous-total"};
        List<String[]> rows = new ArrayList<>();
        for (LigneCommande lc : sc.getLignes()) {
            rows.add(new String[]{
                    "Offre #" + lc.getOffreId(),
                    String.valueOf(lc.getQuantite()),
                    FormatUtil.formaterMontant(lc.getPrixUnitaireFige()),
                    FormatUtil.formaterMontant(lc.getSousTotalLigne())
            });
        }
        List<String> totaux = List.of("Sous-total vendeur : " + FormatUtil.formaterMontant(sc.getSousTotal()));
        return new DocumentImpression("BON DE PRÉPARATION", sc.getNumero(),
                FormatUtil.formaterDate(sc.getDateCreation()), infos, cols, rows, totaux);
    }

    public static DocumentImpression etiquetteExpedition(SousCommande sc, Expedition exp, String nomBoutique) {
        List<String> infos = List.of(
                "Expéditeur : " + nomBoutique,
                "Transporteur : " + exp.getTransporteur(),
                "Numéro de suivi : " + exp.getNumeroSuivi(),
                "Sous-commande : " + sc.getNumero()
        );
        String[] cols = {"Colis", "Statut", "Date"};
        List<String[]> rows = List.<String[]>of(new String[]{
                exp.getNumeroSuivi(), exp.getStatutActuel().name(), FormatUtil.formaterDate(exp.getDateCreation())
        });
        List<String> totaux = List.of("Signature transporteur : ______________________");
        return new DocumentImpression("ÉTIQUETTE D'EXPÉDITION", exp.getNumeroSuivi(),
                FormatUtil.formaterDate(exp.getDateCreation()), infos, cols, rows, totaux);
    }

    public static DocumentImpression releveVendeur(ReleveVendeur releve) {
        List<String> infos = List.of(
                "Boutique : " + releve.getNomBoutique(),
                "Période : du " + FormatUtil.formaterDate(releve.getDebut()) + " au " + FormatUtil.formaterDate(releve.getFin()),
                "Nombre de sous-commandes payées : " + releve.getNombreSousCommandes()
        );
        String[] cols = {"Indicateur financier", "Montant"};
        List<String[]> rows = List.of(
                new String[]{"Chiffre d'affaires brut", FormatUtil.formaterMontant(releve.getChiffreAffairesBrut())},
                new String[]{"Commissions plateforme", FormatUtil.formaterMontant(releve.getTotalCommissions())},
                new String[]{"Montant net à reverser", FormatUtil.formaterMontant(releve.getMontantNetAReverser())}
        );
        List<String> totaux = List.of("NET À REVERSER : " + FormatUtil.formaterMontant(releve.getMontantNetAReverser()));
        return new DocumentImpression("RELEVÉ VENDEUR", "REL-" + releve.getBoutiqueId(),
                FormatUtil.formaterDate(LocalDateTime.now()), infos, cols, rows, totaux);
    }

    public void afficherApercu(JFrame parent) {
        JDialog dialog = new JDialog(parent, "Aperçu avant impression — " + titreDocument, true);
        dialog.setSize(680, 760);
        dialog.setLocationRelativeTo(parent);
        dialog.setLayout(new BorderLayout());

        JPanel pagePanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                dessiner(g2, 40, 40, getWidth() - 80);
                g2.dispose();
            }
        };
        pagePanel.setBackground(Color.WHITE);
        pagePanel.setPreferredSize(new Dimension(620, 780));
        pagePanel.setBorder(BorderFactory.createLineBorder(Color.GRAY));

        JPanel barreBoutons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton btnImprimer = new JButton("Imprimer / Enregistrer en PDF");
        JButton btnFermer = new JButton("Fermer");
        btnImprimer.addActionListener(e -> lancerImpression(dialog));
        btnFermer.addActionListener(e -> dialog.dispose());
        barreBoutons.add(btnImprimer);
        barreBoutons.add(btnFermer);

        dialog.add(new JScrollPane(pagePanel), BorderLayout.CENTER);
        dialog.add(barreBoutons, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void lancerImpression(JDialog dialog) {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(titreDocument + " - " + numero);
        job.setPrintable(this);
        if (job.printDialog()) {
            try {
                job.print();
                JOptionPane.showMessageDialog(dialog, "Impression lancée avec succès.");
            } catch (PrinterException ex) {
                JOptionPane.showMessageDialog(dialog, "Erreur d'impression : " + ex.getMessage(),
                        "Impression", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    @Override
    public int print(Graphics graphics, PageFormat pageFormat, int pageIndex) {
        if (pageIndex > 0) {
            return NO_SUCH_PAGE;
        }
        Graphics2D g2 = (Graphics2D) graphics;
        int x = (int) pageFormat.getImageableX() + 20;
        int y = (int) pageFormat.getImageableY() + 20;
        int largeur = (int) pageFormat.getImageableWidth() - 40;
        dessiner(g2, x, y, largeur);
        return PAGE_EXISTS;
    }

    private void dessiner(Graphics2D g2, int x, int y, int largeur) {
        int curY = y;
        g2.setColor(new Color(21, 94, 79));
        g2.setFont(new Font("SansSerif", Font.BOLD, 16));
        g2.drawString("ISEP PLACE DE MARCHÉ MULTI-VENDEURS", x, curY);
        curY += 22;

        g2.setColor(Color.BLACK);
        g2.setFont(new Font("SansSerif", Font.BOLD, 14));
        g2.drawString(titreDocument + "  |  N° " + numero, x, curY);
        curY += 18;

        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.drawString("Date d'émission : " + dateEmission, x, curY);
        curY += 10;
        g2.drawLine(x, curY, x + largeur, curY);
        curY += 20;

        for (String info : enteteInfos) {
            g2.drawString(info, x, curY);
            curY += 16;
        }
        curY += 12;

        // En-tête du tableau
        int colW = largeur / Math.max(1, colonnes.length);
        g2.setColor(new Color(230, 238, 236));
        g2.fillRect(x, curY - 14, largeur, 20);
        g2.setColor(Color.BLACK);
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        for (int i = 0; i < colonnes.length; i++) {
            g2.drawString(colonnes[i], x + 4 + i * colW, curY);
        }
        curY += 20;

        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        for (String[] row : lignesTableau) {
            for (int i = 0; i < row.length && i < colonnes.length; i++) {
                g2.drawString(row[i] != null ? row[i] : "", x + 4 + i * colW, curY);
            }
            curY += 18;
        }

        curY += 8;
        g2.drawLine(x, curY, x + largeur, curY);
        curY += 22;

        g2.setFont(new Font("SansSerif", Font.BOLD, 12));
        for (String total : totaux) {
            g2.drawString(total, x, curY);
            curY += 18;
        }
    }
}
