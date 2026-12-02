package main.ui;

import main.model.*;
import main.ui.design.*;
import main.logic.*;
import main.logic.player.*;
import java.io.*;
import java.awt.*;
import javax.swing.*;
import main.network.handshake.HandshakeResult;
import main.network.protocol.Role;

public class MainMenu{
    
    private JFrame Frame;
    private CardLayout Cards = new CardLayout();
    private JPanel root = new JPanel(Cards);

    private ProfileMenu profileMenu;
    private LeaderboardMenu leaderboardMenu;
    private PlayerVSComputerMenu playerVSComputerMenu;
    private PlayerVSPlayerMenu playerVSPlayerMenu;

    private ShipPlacerMenu shipPlacerMenu;
    private InGameMenu inGameMenu;

    private PlayerProfile selected;
    private PlayerProfile playerProfile;
    private PlayerProfile computerProfile;
    private PlayerProfile remoteProfile;
    private HumanPlayer playerPlayer = null;
    private AIPlayer computerPlayer = null;
    private RemotePlayer remotePlayer = null;
    private MatchRecord matchRecord = null;

    private OnlineMatchController onlineController = null;

    public MainMenu(){
        int width = 1200;
        int height = 800;
        this.Frame = new JFrame("Battleships");
        this.Frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        this.Frame.setSize(width, height);
        this.Frame.setLocationRelativeTo(null);
        
        ImageIcon icon = new ImageIcon("./src/resources/BattleshipsIcon.png");
        this.Frame.setIconImage(icon.getImage());

        root.add(BuildHome(), "HOME");

        profileMenu = new ProfileMenu(this);
        root.add(profileMenu, "PROFILE");

        leaderboardMenu = new LeaderboardMenu(this);
        root.add(leaderboardMenu, "LEADERBOARD");

        playerVSComputerMenu = new PlayerVSComputerMenu(this);
        root.add(playerVSComputerMenu, "PVC");

        playerVSPlayerMenu = new PlayerVSPlayerMenu(this);
        root.add(playerVSPlayerMenu, "PVP");

        shipPlacerMenu = new ShipPlacerMenu(this);
        root.add(shipPlacerMenu, "SHIPPLACER");
        
        inGameMenu = new InGameMenu(this);
        root.add(inGameMenu, "INGAME");

        this.Frame.setResizable(false);
        this.Frame.setContentPane(root);
        this.Frame.setVisible(true);
    }
    
    public void setSelectedProfile(PlayerProfile profile){
        this.selected = profile;
    }

    public void setPlayer(PlayerProfile profile){
        this.playerProfile = profile;
        this.playerPlayer = new HumanPlayer(profile.getPlayerName());
    }

    public void setComputer(PlayerProfile profile){
        clearOnline();
        this.computerProfile = profile;
        this.computerPlayer = new AIPlayer(profile.getPlayerName());
    }
    
    public void setRemote(PlayerProfile profile){
        this.remoteProfile = profile;
        this.remotePlayer = new RemotePlayer(profile.getPlayerName());
    }

    public PlayerProfile getSelectedProfile(){
        return selected;
    }
    
    public PlayerProfile getPlayerProfile(){
        return playerProfile;
    }

    public HumanPlayer getPlayerPlayer(){
        return playerPlayer;
    }

    public PlayerProfile getComputerProfile(){
        return computerProfile;
    }

    public AIPlayer getComputerPlayer(){
        return computerPlayer;
    }

    public PlayerProfile getRemoteProfile(){
        return remoteProfile;
    }

    public RemotePlayer getRemotePlayer(){
        return remotePlayer;
    }
    
    public Player getOpponentPlayer(){
        return remotePlayer != null ? remotePlayer : computerPlayer;
    }

    public Player getPlayerOne(){
        if(matchRecord.getPlayerOne().getPlayerName().equals(playerPlayer.getPlayerName()))
            return playerPlayer;
        else
            return getOpponentPlayer();
    }

    public Player getPlayerTwo(){
        if(matchRecord.getPlayerTwo().getPlayerName().equals(playerPlayer.getPlayerName()))
            return playerPlayer;
        else
            return getOpponentPlayer();
    }

    public MatchRecord getMatchRecord(){
        return matchRecord;
    }
    
    public boolean getPlayerSide(){
        if(matchRecord.getPlayerOne().getPlayerName().equals(playerPlayer.getPlayerName()))
            return false;
        else
            return true;
    }

    public OnlineMatchController getOnlineController(){
        return onlineController;
    }

    public void StartMatch(PlayerProfile profileOne, PlayerProfile profileTwo){
        matchRecord = new MatchRecord(profileOne, profileTwo);
    }

    public void StartOnlineMatch(HandshakeResult result, PlayerProfile me, PlayerProfile opponent){
        clearOnline();
        setPlayer(me);
        setRemote(opponent);

        if(result.isStartFirst()) StartMatch(me, opponent);
        else StartMatch(opponent, me);

        boolean isHost = result.getRole() == Role.HOST;
        OnlineMatchController controller = new OnlineMatchController(result.getConnection(), playerPlayer, remotePlayer, matchRecord, inGameMenu, isHost, result.isStartFirst());
        inGameMenu.setController(controller); 
        
        controller.setOnGameStart(() -> {
            inGameMenu.Refresh();
            Show("INGAME");
        });
        controller.setOnOpponentLeft(() -> {
            clearOnline();
            Show("PVP");
            JOptionPane.showMessageDialog(Frame, "Your opponent left the match.");
        });

        onlineController = controller;
        result.getConnection().attach(controller);

        shipPlacerMenu.Refresh();
        Show("SHIPPLACER");
    }
    
    public ProfileMenu getProfileMenu(){
        return profileMenu;
    }

    public LeaderboardMenu getLeaderboardMenu(){
        return leaderboardMenu;
    }

    public PlayerVSComputerMenu getPlayerVSComputerMenu(){
        return playerVSComputerMenu;
    }

    public PlayerVSPlayerMenu getPlayerVSPlayerMenu(){
        return playerVSPlayerMenu;
    }

    public ShipPlacerMenu getShipPlacerMenu(){
        return shipPlacerMenu;
    }
    
    public InGameMenu getInGameMenu(){
        return inGameMenu;
    }

    public void Show(String screen){
        Cards.show(root, screen);
    }

    private PaperPanel BuildHome(){
        PaperPanel background = new PaperPanel();
        background.setLayout(new BorderLayout());

        SketchButton profileButton = new SketchButton("", () -> Show("PROFILE"));
        profileButton.setIcon(new SketchProfileIcon());
        profileButton.setPreferredSize(new Dimension(60, 60));
        profileButton.setToolTipText("Profile");
        SketchButton pvcButton = new SketchButton("PLAYER VS COMPUTER", () -> Show("PVC"));
        SketchButton pvpButton = new SketchButton("PLAYER VS PLAYER", () -> Show("PVP"));
        SketchButton leaderboardButton = new SketchButton("LEADERBOARD", () -> Show("LEADERBOARD"));
        
        JPanel topRightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        topRightPanel.setOpaque(false);
        topRightPanel.add(profileButton);
        background.add(topRightPanel, BorderLayout.NORTH);

        JPanel centerPanel = new JPanel();
        centerPanel.setOpaque(false);
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));

        ImageIcon originalIcon = new ImageIcon("./src/resources/BattleshipsLogo.png");
        Image scaledImage = originalIcon.getImage().getScaledInstance(600, 300, Image.SCALE_SMOOTH);
        ImageIcon resizedIcon = new ImageIcon(scaledImage);
        JLabel imageLabel = new JLabel(resizedIcon);
        imageLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        Dimension mainButtonsDimension = new Dimension(400, 600);

        pvcButton.setMaximumSize(mainButtonsDimension);
        pvpButton.setMaximumSize(mainButtonsDimension);
        leaderboardButton.setMaximumSize(mainButtonsDimension);

        pvcButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        pvpButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        leaderboardButton.setAlignmentX(Component.CENTER_ALIGNMENT);

        centerPanel.add(Box.createVerticalGlue());
        centerPanel.add(imageLabel);
        centerPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        centerPanel.add(pvcButton);
        centerPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        centerPanel.add(pvpButton);
        centerPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        centerPanel.add(leaderboardButton);
        centerPanel.add(Box.createVerticalGlue());

        background.add(centerPanel, BorderLayout.CENTER);
        return background;
    }

    public void clearOnline(){
        if(onlineController != null) onlineController.leave();
        onlineController = null;
        remotePlayer = null;
        remoteProfile = null;
        inGameMenu.setController(null);
    }

}
