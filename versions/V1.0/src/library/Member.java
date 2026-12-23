package library;

public class Member {
    private static int nextMemberID = 1;

    private String firstName;
    private String lastName;
    private int memberID;

    public Member() {
        this("", "");
    }

    public Member(String firstName, String lastName) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.memberID = nextMemberID++;
    }

    public int getMemberID() {
        return memberID;
    }

    public String getName() {
        return (firstName + " " + lastName).trim();
    }

    public void setName(String firstName, String lastName) {
        this.firstName = firstName;
        this.lastName = lastName;
    }

    @Override
    public String toString() {
        return "Member ID: " + memberID + ", Name: " + getName();
    }
}
