package main.logic;

import main.model.*;
import main.database.*;
import main.network.*;
import main.network.protocol.*;
import main.logic.player.*;
import java.sql.SQLException;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class OnlineMatchController implements ConnectionListener, MatchController{

    private enum Stage{ PLACING, MY_TURN, WAITING_RESULT, OPPONENT_TURN, EXCHANGING, FINISHED }

    private static final int BOARD_TIMEOUT_MS = 3000;

    private final MessageChannel channel;
    private final HumanPlayer player;
    private final RemotePlayer opponent; 
    private final MatchRecord match;
    private final MatchView view;
    private final boolean isHost;
    private final boolean iStart;

    private final PlayerProfileRepository playerProfileRepository = new PlayerProfileRepository();
    private final MatchRepository matchRepository = new MatchRepository();

    private Stage stage = Stage.PLACING;
    private boolean iAmReady = false;
    private boolean opponentReady = false;
    private int pendingRow = -1;
    private int pendingCol = -1;

    private String winnerName = null;
    private boolean boardSent = false;
    private boolean boardReceived = false;
    private Timer exchangeTimer;

    private Runnable onGameStart = () -> {};
    private Runnable onOpponentLeft = () -> {};
    
    public OnlineMatchController(MessageChannel channel, HumanPlayer player, RemotePlayer opponent, MatchRecord match, MatchView view, boolean isHost, boolean iStart){
        this.channel = channel;
        this.player = player;
        this.opponent = opponent;
        this.match = match;
        this.view = view;
        this.isHost = isHost;
        this.iStart = iStart;
    }

    public void setOnGameStart(Runnable r){ this.onGameStart = r; }
    public void setOnOpponentLeft(Runnable r){ this.onOpponentLeft = r; }

    public void shipsPlaced(){
        if(stage != Stage.PLACING || iAmReady) return;
        iAmReady = true;

        if(!channel.send(Message.shipsReady())){
            abandon();
            return;
        }
        tryStart();
    }
    
    @Override
    public void playerShot(int row, int col){
        if(stage != Stage.MY_TURN) return;
        if(player.getPlayerBoard().getBoard()[row][col].getPlayerHit() != 0) return;

        pendingRow = row;
        pendingCol = col;
        stage = Stage.WAITING_RESULT;
        view.setAttackEnabled(false);

        if(!channel.send(Message.attack(row, col)))
            abandon();
    }

    public void leave(){
        if(stage == Stage.FINISHED) return;
        stage = Stage.FINISHED;
        stopTimer();
        channel.close();
    }

    @Override
    public void onMessage(Message message){
        SwingUtilities.invokeLater(() -> handle(message));    
    }

    @Override
    public void onDisconnect(){
        SwingUtilities.invokeLater(this::handleDisconnect);
    }

    public void handle(Message message){
        if(stage == Stage.FINISHED) return;

        switch(message.getType()){
            case SHIPS_READY:
                onShipsReady();
                break;
            case ATTACK:
                onAttack(message);
                break;
            case ATTACK_RESULT:
                onAttackResult(message);
                break;
            case BOARD_REVEAL:
                onBoardReveal(message);
                break;
            default: 
                protocolViolation();
        }
    }

    public void handleDisconnect(){
        switch(stage){
            case FINISHED:
                return;
            case EXCHANGING:
                finishMatch();
                return;
            default:
                abandon();
        }
    }

    private void onShipsReady(){
        if(stage != Stage.PLACING || opponentReady){
            protocolViolation();
            return;
        }
        opponentReady = true;
        tryStart();
    }

    private void tryStart(){
        if(stage != Stage.PLACING || !iAmReady || !opponentReady) return;

        stage = iStart ? Stage.MY_TURN : Stage.OPPONENT_TURN;
        view.setAttackEnabled(iStart);
        onGameStart.run();
    }

    private void onAttack(Message m){
        if(stage != Stage.OPPONENT_TURN){
            protocolViolation();
            return;
        }

        Board board = player.getPlayerBoard();
        ShotResult result = board.Shoot(m.getRow(), m.getCol());
        if(result == ShotResult.ALREADY_SHOT){
            protocolViolation();
            return;
        }

        opponent.recordHit(result == ShotResult.HIT);
        boolean over = !board.HasShipsLeft();

        if(!channel.send(Message.attackResult(m.getRow(), m.getCol(), result, over))){
            abandon();
            return;
        }

        view.repaintBoards();
        view.refreshStats();

        if(over){
            beginExchange(opponent.getPlayerName());
        }else{
            stage = Stage.MY_TURN;
            view.setAttackEnabled(true);
        }
    }

    private void onAttackResult(Message m){
        if(stage != Stage.WAITING_RESULT || m.getRow() != pendingRow || m.getCol() != pendingCol || m.getResult() == ShotResult.ALREADY_SHOT || (m.isGameOver() && m.getResult() != ShotResult.HIT)){
            protocolViolation();
            return;
        }
        
        player.applyShotResult(pendingRow, pendingCol, m.getResult());
        view.repaintBoards();
        view.refreshStats();

        if(m.isGameOver()){
            beginExchange(player.getPlayerName());
        }else{
            stage = Stage.OPPONENT_TURN;
        }
    }

    private void beginExchange(String winner){
        winnerName = winner;
        stage = Stage.EXCHANGING;
        view.setAttackEnabled(false);

        try{
            channel.send(Message.boardReveal(player.getPlayerBoard().BoardToString()));
        }catch(Exception e){}

        boardSent = true;

        exchangeTimer = new Timer(BOARD_TIMEOUT_MS, e -> finishMatch());
        exchangeTimer.setRepeats(false);
        exchangeTimer.start();

        tryFinish();
    }

    private void onBoardReveal(Message m){
        if(stage != Stage.EXCHANGING || boardReceived){
            protocolViolation();
            return;
        }
        boardReceived = true;

        try{
            Board revealed = opponent.getPlayerBoard();
            revealed.StringToBoard(m.getLayout());

            Cell[][] mine = player.getPlayerBoard().getBoard();
            Cell[][] theirs = revealed.getBoard();
            for(int i = 0; i < 10; i++){
                for(int j = 0; j < 10; j++){
                    if(mine[i][j].getPlayerHit() != 0)
                        theirs[i][j].setEnemyHit(1);
                }
            }
        }catch(IllegalArgumentException e){
            e.printStackTrace();
        }

        tryFinish();
    }

    private void tryFinish(){
        if(boardSent && boardReceived) finishMatch();
    }

    private void finishMatch(){
        if(stage == Stage.FINISHED) return;
        stage = Stage.FINISHED;
        stopTimer();

        match.setWinner(winnerName);
        match.setTotalCorrectHits(player.getCorrectHits() + opponent.getCorrectHits());
        match.setTotalWrongHits(player.getWrongHits() + opponent.getWrongHits());
        if(isHost){
            try{
                matchRepository.create(match);
                playerProfileRepository.updateHits(player);
                playerProfileRepository.updateHits(opponent);
            }catch(SQLException e){
                e.printStackTrace();
            }
        }

        view.setAttackEnabled(false);
        view.showEndScreen();
        channel.close();
    }

    private void protocolViolation(){
        System.err.println("Protocol violation in stage " + stage);
        abandon();
    }

    private void abandon(){
        if(stage == Stage.FINISHED) return;
        stage = Stage.FINISHED;
        stopTimer();
        channel.close();
        view.setAttackEnabled(false);
        onOpponentLeft.run();
    }

    private void stopTimer(){
        if(exchangeTimer != null) exchangeTimer.stop();
    }
}
