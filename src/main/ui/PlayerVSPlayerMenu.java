package main.ui;

import main.model.*;
import main.database.*;
import main.ui.design.*;
import main.network.server.GameServer;
import main.network.client.GameClient;
import main.network.handshake.*;
import main.network.protocol.Role;
import java.io.IOException;
import java.awt.*;
import java.awt.event.*;
import java.net.*;
import java.sql.SQLException;
import java.util.Collections;
import javax.swing.*;

public class PlayerVSPlayerMenu extends PaperPanel{
    
    private static final Font HEADER_FONT = new Font(Font.MONOSPACED, Font.BOLD, 45);
    private static final Font LIST_FONT = new Font(Font.MONOSPACED, Font.BOLD, 18);

    private final Color ink = new Color(35, 75, 155);

    private final PlayerProfileRepository profileRepository = new PlayerProfileRepository();
    private final SketchLabel selectedProfileLabel = new SketchLabel("");
   
    private PlayerProfile selectedProfile = null;
    private MainMenu menu;
    
    private SketchButton hostButton;
    private SketchLabel hostStatus;
    private SketchLabel hostDetails;
    private GameServer gameServer = null;

    private SketchButton joinButton;
    private SketchLabel joinStatus;
    private SketchTextArea joinCode;
    private GameClient gameClient = null;

    public PlayerVSPlayerMenu(MainMenu menu){
        this.menu = menu;
    
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(30, 50, 30, 50));

        SketchLabel title = new SketchLabel("Player vs. Player");
        title.setFont(HEADER_FONT);
        title.setBorder(BorderFactory.createEmptyBorder(150, 0, 20, 0));
        title.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(title, BorderLayout.CENTER);
        
        selectedProfileLabel.setFont(LIST_FONT);
        selectedProfileLabel.setBorder(BorderFactory.createEmptyBorder(30, 0, 10, 0));
        selectedProfileLabel.setHorizontalAlignment(SwingConstants.CENTER);
        top.add(selectedProfileLabel, BorderLayout.SOUTH);
        
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);

        JPanel hostSection = BuildHostSection();
        JPanel joinSection = BuildJoinSection();
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weighty = 1;

        gbc.gridx = 0;
        gbc.weightx = 1;
        gbc.insets = new Insets(0, 0, 0, 20);
        body.add(hostSection, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.insets = new Insets(0, 0, 0, 0);
        body.add(joinSection, gbc);

        add(top, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        add(BuildBottomBar(menu), BorderLayout.SOUTH);

        addComponentListener(new ComponentAdapter(){
            @Override
            public void componentShown(ComponentEvent e){ Refresh(); }
        });

        Refresh();
    }
    
    private void Refresh(){
        selectedProfile = menu.getSelectedProfile();
        selectedProfileLabel.setText(selectedProfile == null ? "Please select a profile first!" : "You play as: " + selectedProfile.getPlayerName());
        
        cancelAll();
    }
    
    private JPanel BuildHostSection(){
      
        JPanel section = new JPanel(new BorderLayout(0, 15));
        section.setOpaque(false);
        section.setBorder(BorderFactory.createEmptyBorder(40,80,40,80));
        
        SketchLabel hostLabel = new SketchLabel("Host Code");
        hostLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        hostLabel.setHorizontalAlignment(SwingConstants.CENTER);
    
        hostDetails = new SketchLabel("");
        hostDetails.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        hostDetails.setHorizontalAlignment(SwingConstants.CENTER);
        
        JPanel codePanel = new JPanel(new BorderLayout());
        codePanel.setOpaque(false);
        codePanel.add(hostLabel, BorderLayout.NORTH);
        codePanel.add(hostDetails, BorderLayout.CENTER);

        hostStatus = new SketchLabel("Host a game ...");
        
        hostButton = new SketchButton("HOST", () -> {
            if(gameServer == null) startHosting();
            else stopHosting();
        });
        hostButton.setPreferredSize(new Dimension(120, 60));

        section.add(codePanel, BorderLayout.NORTH);
        section.add(hostButton, BorderLayout.CENTER);
        section.add(hostStatus, BorderLayout.SOUTH);
        return section;
    }

    private void startHosting(){
        if(selectedProfile == null){
            hostStatus.setText("Select a profile!");
            return;
        }

        GameServer server;
        try{
            server = new GameServer(0, selectedProfile.getPlayerName(), 3000);
        }catch(IOException e){
            e.printStackTrace();
            hostStatus.setText("Could not open the port!");
            return;
        }

    gameServer = server;
        hostDetails.setText(localAddress() + ":" + server.getPort());
        hostStatus.setText("Waiting for opponent ...");
        hostButton.setText("Cancel");
        joinButton.setEnabled(false);

        server.start(new Handshake(server, selectedProfile));
    }

    private void stopHosting(){
        GameServer server = gameServer;
        gameServer = null;
        if(server != null) server.cancel();
        resetHost("Host a game ...");
    }

    private void resetHost(String message){
        hostButton.setText("HOST");
        hostDetails.setText("");
        hostStatus.setText(message);
        joinButton.setEnabled(true);
    }

    private JPanel BuildJoinSection(){
        JPanel section = new JPanel(new BorderLayout(0,15));
        section.setOpaque(false);
        section.setBorder(BorderFactory.createEmptyBorder(40,80,40,80));
        
        SketchLabel joinLabel = new SketchLabel("Join Code");
        joinLabel.setHorizontalAlignment(SwingConstants.CENTER);

        joinCode = new SketchTextArea();
        
        JPanel codePanel = new JPanel(new BorderLayout());
        codePanel.setOpaque(false);
        codePanel.add(joinLabel, BorderLayout.NORTH);
        codePanel.add(joinCode, BorderLayout.CENTER);

        joinStatus = new SketchLabel("Join a game ...");
        
        joinButton = new SketchButton("JOIN", () -> {
            if(gameClient == null) startJoining();
            else{
                stopJoining();
                joinCode.setText("");
            }
        });
        joinButton.setPreferredSize(new Dimension(120, 60));

        section.add(codePanel, BorderLayout.NORTH);
        section.add(joinButton, BorderLayout.CENTER);
        section.add(joinStatus, BorderLayout.SOUTH);
        return section;
    }
    
    private void startJoining(){
        if(selectedProfile == null){
            joinStatus.setText("Select a profile!");
            return;
        }

        String[] address;
        try{
            address = parseCode(joinCode.getText());
        }catch(IllegalArgumentException e){
            joinStatus.setText(e.getMessage());
            return;
        }

        GameClient client = new GameClient(address[0], Integer.parseInt(address[1]), selectedProfile.getPlayerName(), 3000, 3000);
        
        gameClient = client;
        joinStatus.setText("Joining the match ...");
        joinButton.setText("Cancel");
        hostButton.setEnabled(false);

        client.start(new Handshake(client, selectedProfile));
    }

    private void stopJoining(){
        GameClient client = gameClient;
        gameClient = null;
        if(client != null) client.cancel();
        resetJoin("Join a game ...");
    }

    private void resetJoin(String message){
        joinButton.setText("JOIN");
        joinStatus.setText(message);
        hostButton.setEnabled(true);
    }

    private void cancelAll(){
        stopHosting();
        stopJoining();
    }

    private JPanel BuildBottomBar(MainMenu menu){
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);

        SketchButton backButton = new SketchButton("BACK", () -> {
            cancelAll();
            menu.Show("HOME");            
        });
        bar.add(backButton, BorderLayout.WEST);
        return bar;
    }
    
    private class Handshake implements HandshakeListener{
        private final Object session;
        private final PlayerProfile me;

        Handshake(Object session, PlayerProfile me){
            this.session = session;
            this.me = me;
        }

        private boolean isCurrent(){
            return session == gameServer || session == gameClient;
        }

        private void release(String message){
            if(session == gameServer){
                gameServer = null;
                resetHost(message);
            }else if(session == gameClient){
                gameClient = null;
                resetJoin(message);
            }
        }

        @Override
        public void onSuccess(HandshakeResult result){
            boolean host = result.getRole() == Role.HOST;
            PlayerProfile opponent = null;
            
            try{
                opponent = host ? findOrCreate(result.getOpponentName()) : new PlayerProfile(result.getOpponentName(), 0, 0);
            }catch(SQLException e){
                e.printStackTrace();
                result.getConnection().close();
                SwingUtilities.invokeLater(() -> {
                    if(isCurrent()) 
                        release("Database error!");
                });
            }

            final PlayerProfile opponentProfile = opponent;
            SwingUtilities.invokeLater(() -> {
                if(!isCurrent()){
                    result.getConnection().close();
                    return;
                }
                release(host ? "Host a game ..." : "Join a game ...");
                menu.StartOnlineMatch(result, me, opponentProfile);
            });
        }

        @Override
        public void onFailure(HandshakeFailure reason){
            SwingUtilities.invokeLater(() -> {
                if(reason == HandshakeFailure.CANCELLED) return;
                if(isCurrent()) release(describe(reason));
            });
        }
    }

    private PlayerProfile findOrCreate(String name) throws SQLException{
        PlayerProfile profile = profileRepository.findProfile(name);
        if(profile == null){
            profileRepository.create(name);
            profile = profileRepository.findProfile(name);
        }
        if(profile == null)
            throw new SQLException("Profile not found after create: " + name);
        return profile;
    }

    private static String[] parseCode(String text){
        String code = text == null ? "" : text.trim();
        int idx = code.lastIndexOf(':');
        if(idx <= 0 || idx == code.length() - 1)
            throw new IllegalArgumentException("Code looks like address:port");

        String host = code.substring(0, idx).trim();
        int port;
        try{
            port = Integer.parseInt(code.substring(idx + 1).trim());
        }catch(NumberFormatException e){
            throw new IllegalArgumentException("Invalid port!");
        }
        if(port < 1 || port > 65535)
            throw new IllegalArgumentException("Invalid port!");

        return new String[]{host, String.valueOf(port)};
    }

    private static String localAddress(){
        try{
            for(NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())){
                String name = ni.getName();
                if(!ni.isUp() || ni.isLoopback() || ni.isVirtual() || name.startsWith("docker") || name.startsWith("br-") || name.startsWith("veth") || name.startsWith("virbr"))
                    continue;

                for(InetAddress a : Collections.list(ni.getInetAddresses()))
                    if(a instanceof Inet4Address && !a.isLoopbackAddress() && !a.isLinkLocalAddress())
                        return a.getHostAddress();
            }
        }catch(SocketException e){
            e.printStackTrace();
        }
        return "127.0.0.1";
    }

    private static String describe(HandshakeFailure reason){
        switch(reason){
            case CONNECTION_REFUSED: return "Nobody is listening there!";
            case TIMEOUT: return "No answer. Try again!";
            case REJECTED: return "The host refused you!";
            case INVALID_RESPONSE: return "That is not a Battleships game!";
            case CONNECTION_LOST: return "Connection lost!";
            default: return "Could not connect!";
        }
    }
}

