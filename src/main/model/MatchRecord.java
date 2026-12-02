package main.model;

import java.time.*;

public class MatchRecord{

    private PlayerProfile PlayerOne;
    private PlayerProfile PlayerTwo;
    private PlayerProfile Winner;
    private int TotalCorrectHits;
    private int TotalWrongHits;
    private LocalDateTime StartTime, EndTime;

    public MatchRecord(PlayerProfile PlayerOne, PlayerProfile PlayerTwo){
        this.PlayerOne = PlayerOne;
        this.PlayerTwo = PlayerTwo;
        this.Winner = null;
        this.TotalCorrectHits = 0;
        this.TotalWrongHits = 0;
        this.StartTime = LocalDateTime.now();
        this.EndTime = null;
    }

    public MatchRecord(PlayerProfile PlayerOne, PlayerProfile PlayerTwo, PlayerProfile Winner, int TotalCorrectHits, int TotalWrongHits, LocalDateTime StartTime, LocalDateTime EndTime){
        this.PlayerOne = PlayerOne;
        this.PlayerTwo = PlayerTwo;
        this.Winner = Winner;
        this.TotalCorrectHits = TotalCorrectHits;
        this.TotalWrongHits = TotalWrongHits;
        this.StartTime = StartTime;
        this.EndTime = EndTime;
    }

    public void setWinner(String WinnerName){
        if(PlayerOne.getPlayerName().equals(WinnerName)){
            Winner = PlayerOne;
        }else{
            Winner = PlayerTwo;
        }
        EndTime = LocalDateTime.now();
    }
    
    public void setTotalCorrectHits(int hits){
        TotalCorrectHits = hits;
    }

    public void setTotalWrongHits(int hits){
        TotalWrongHits = hits;
    }

    public PlayerProfile getPlayerOne(){
        return PlayerOne;
    }

    public PlayerProfile getPlayerTwo(){
        return PlayerTwo;
    }

    public PlayerProfile getWinner(){
        return Winner;
    }
    
    public int getTotalCorrectHits(){
        return TotalCorrectHits;
    }

    public int getTotalWrongHits(){
        return TotalWrongHits;
    }

    public LocalDateTime getStartTime(){
        return StartTime;
    }

    public LocalDateTime getEndTime(){
        return EndTime;
    }
}
