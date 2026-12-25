package com.krikbuzz.live.scoring;

public record DeliveryCommand(
        DeliveryType type,
        int batRuns,
        DismissalType dismissalType
) {
    public static DeliveryCommand dot() {
        return new DeliveryCommand(DeliveryType.DOT, 0, null);
    }

    public static DeliveryCommand runs(int runs) {
        return switch (runs) {
            case 0 -> dot();
            case 1 -> new DeliveryCommand(DeliveryType.RUN_1, 1, null);
            case 2 -> new DeliveryCommand(DeliveryType.RUN_2, 2, null);
            case 3 -> new DeliveryCommand(DeliveryType.RUN_3, 3, null);
            case 4 -> new DeliveryCommand(DeliveryType.FOUR, 4, null);
            case 6 -> new DeliveryCommand(DeliveryType.SIX, 6, null);
            default -> throw new IllegalArgumentException("Unsupported legal run value: " + runs);
        };
    }

    public static DeliveryCommand wide() {
        return new DeliveryCommand(DeliveryType.WIDE, 0, null);
    }

    public static DeliveryCommand noBall(int batRuns) {
        if (batRuns != 0 && batRuns != 1 && batRuns != 2 && batRuns != 3 && batRuns != 4 && batRuns != 6) {
            throw new IllegalArgumentException("Unsupported no-ball bat runs: " + batRuns);
        }
        return new DeliveryCommand(DeliveryType.NO_BALL, batRuns, null);
    }

    public static DeliveryCommand wicket(DismissalType dismissalType) {
        if (dismissalType == null) {
            throw new IllegalArgumentException("Dismissal type is required for wicket");
        }
        return new DeliveryCommand(DeliveryType.WICKET, 0, dismissalType);
    }

    public boolean isLegal() {
        return type != DeliveryType.WIDE && type != DeliveryType.NO_BALL;
    }

    public boolean isWicket() {
        return type == DeliveryType.WICKET;
    }

    public ExtraType extraType() {
        return switch (type) {
            case WIDE -> ExtraType.WIDE;
            case NO_BALL -> ExtraType.NO_BALL;
            default -> ExtraType.NONE;
        };
    }

    public int extras() {
        return isLegal() ? 0 : 1;
    }
}
