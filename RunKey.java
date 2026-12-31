
public class RunKey{
    private final int targetSum;
    private final int length;

    public RunKey(int targetSum,int length) {
        this.targetSum = targetSum;
        this.length = length;
    }

    public int getTargetSum() {
        return this.targetSum;
    }

    public int getLength() {
        return this.length;
    }

}