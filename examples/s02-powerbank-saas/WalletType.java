package cn.itbeien.power.settlement.domain.model;

/**
 * 二级钱包类型（8 位编码，第 3、4 位标识二级钱包）
 * 修复原代码 P0 缺陷：CAPITAL_POOL_WALLET 收入科目修正为 10020001（原与支出科目 10020002 冲突）。
 *
 * @author 贝恩聊架构
 */
public enum WalletType {
    ORDER_WALLET("订单分润钱包", "10010000"),
    CAPITAL_POOL_WALLET("资金池钱包", "10020000");

    private final String walletName;
    private final String walletCode;

    WalletType(String walletName, String walletCode) {
        this.walletName = walletName;
        this.walletCode = walletCode;
    }

    public String getWalletName() { return walletName; }
    public String getWalletCode() { return walletCode; }

    public String incomeCode() {
        return switch (this) {
            case ORDER_WALLET -> "10010001";
            case CAPITAL_POOL_WALLET -> "10020001";
        };
    }

    public String outcomeCode() {
        return switch (this) {
            case ORDER_WALLET -> "10010002";
            case CAPITAL_POOL_WALLET -> "10020002";
        };
    }

    public String accumulateCode() {
        return switch (this) {
            case ORDER_WALLET -> "10010003";
            case CAPITAL_POOL_WALLET -> "10020003";
        };
    }

    public String withdrawnCode() {
        return switch (this) {
            case ORDER_WALLET -> "10010004";
            case CAPITAL_POOL_WALLET -> "10020004";
        };
    }

    public String withdrawingCode() {
        return switch (this) {
            case ORDER_WALLET -> "10010005";
            case CAPITAL_POOL_WALLET -> "10020005";
        };
    }

    public String stopPayCode() {
        return switch (this) {
            case ORDER_WALLET -> "10010006";
            case CAPITAL_POOL_WALLET -> "10020006";
        };
    }
}
