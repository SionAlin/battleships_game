package main.logic.player;

import main.model.Board;

public class RemotePlayer extends Player{

    public RemotePlayer(String playerName){
        super(playerName);
    }

    @Override
    public void makeMove(Board opponentBoard){}

}
