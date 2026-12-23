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
        if (nextMemberID == Integer.MAX_VALUE) {
            throw new IllegalStateException("Member IDs are exhausted.");
        }
        this.firstName = firstName;
        this.lastName = lastName;
        this.memberID = nextMemberID++;
    }

    // Storage restores an existing identity without allocating a new one.
    Member(int memberID, String firstName, String lastName) {
        this.memberID = memberID;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    static int nextID() {
        return nextMemberID;
    }

    static void advanceNextID(int nextID) {
        nextMemberID = Math.max(nextMemberID, nextID);
    }

    String firstNameForStorage() {
        return firstName;
    }

    String lastNameForStorage() {
        return lastName;
    }

    public int getMemberID() {
        return memberID;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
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
