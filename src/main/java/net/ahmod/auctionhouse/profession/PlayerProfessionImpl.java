package net.ahmod.auctionhouse.profession;

public class PlayerProfessionImpl implements PlayerProfession {
    private String profession = NONE;
    @Override public String getProfession() { return profession; }
    @Override public void setProfession(String profession) {
        this.profession = (profession == null || profession.isBlank()) ? NONE : profession;
    }
}
