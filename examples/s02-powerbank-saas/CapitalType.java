package cn.itbeien.power.settlement.domain.model;

/**
 * 三级钱包资金类型（严格对齐真实 13 类 8 位会计科目编码）
 * 修复原代码 P0 缺陷：ADVANCE_PAYMENT 收入科目修正为 10011201（原与支出科目 10011202 冲突）。
 *
 * @author 贝恩聊架构
 */
public enum CapitalType {

    PROFIT("订单分润", "10010100"),
    CAPPING("买宝超时宝", "10010200"),
    WITHDRAWAL("提现手续费", "10010300"),
    ADVANCE("预付款回款", "10010400"),
    DEVICE_DEPOSIT("设备押金", "10020500"),
    INACTIVE_ACCOUNT("非活跃账户", "10020600"),
    ZOMBIE_ACCOUNT("僵尸账户", "10020700"),
    NORMAL_ACCOUNT("正常账户", "10020800"),
    FREEZE_ACCOUNT("冻结账户", "10020900"),
    DEACTIVATE_ACCOUNT("停用账户", "10021000"),
    LOGOUT_ACCOUNT("注销账户", "10021100"),
    ADVANCE_PAYMENT("预付款打款", "10011200"),
    ADJUSTMENT("调账划扣", "10011300");

    private final String capitalName;
    private final String capitalCode;

    CapitalType(String capitalName, String capitalCode) {
        this.capitalName = capitalName;
        this.capitalCode = capitalCode;
    }

    public String getCapitalName() { return capitalName; }
    public String getCapitalCode() { return capitalCode; }

    public String incomeCode() {
        return switch (this) {
            case PROFIT -> "10010101";
            case CAPPING -> "10010201";
            case WITHDRAWAL -> "10010301";
            case ADVANCE -> "10010401";
            case DEVICE_DEPOSIT -> "10020501";
            case INACTIVE_ACCOUNT -> "10020601";
            case ZOMBIE_ACCOUNT -> "10020701";
            case NORMAL_ACCOUNT -> "10020801";
            case FREEZE_ACCOUNT -> "10020901";
            case DEACTIVATE_ACCOUNT -> "10021001";
            case LOGOUT_ACCOUNT -> "10021101";
            case ADVANCE_PAYMENT -> "10011201";
            case ADJUSTMENT -> "10011301";
        };
    }

    public String outcomeCode() {
        return switch (this) {
            case PROFIT -> "10010102";
            case CAPPING -> "10010202";
            case WITHDRAWAL -> "10010302";
            case ADVANCE -> "10010402";
            case DEVICE_DEPOSIT -> "10020502";
            case INACTIVE_ACCOUNT -> "10020602";
            case ZOMBIE_ACCOUNT -> "10020702";
            case NORMAL_ACCOUNT -> "10020802";
            case FREEZE_ACCOUNT -> "10020902";
            case DEACTIVATE_ACCOUNT -> "10021002";
            case LOGOUT_ACCOUNT -> "10021102";
            case ADVANCE_PAYMENT -> "10011202";
            case ADJUSTMENT -> "10011302";
        };
    }

    public String accumulateCode() {
        return switch (this) {
            case PROFIT -> "10010103";
            case CAPPING -> "10010203";
            case WITHDRAWAL -> "10010303";
            case ADVANCE -> "10010403";
            case DEVICE_DEPOSIT -> "10020503";
            case INACTIVE_ACCOUNT -> "10020603";
            case ZOMBIE_ACCOUNT -> "10020703";
            case NORMAL_ACCOUNT -> "10020803";
            case FREEZE_ACCOUNT -> "10020903";
            case DEACTIVATE_ACCOUNT -> "10021003";
            case LOGOUT_ACCOUNT -> "10021103";
            case ADVANCE_PAYMENT -> "10011205";
            case ADJUSTMENT -> "10011303";
        };
    }

    public String withdrawnCode() {
        return switch (this) {
            case PROFIT -> "10010104";
            case CAPPING -> "10010204";
            case WITHDRAWAL -> "10010304";
            case ADVANCE -> "10010404";
            case DEVICE_DEPOSIT -> "10020504";
            case INACTIVE_ACCOUNT -> "10020604";
            case ZOMBIE_ACCOUNT -> "10020704";
            case NORMAL_ACCOUNT -> "10020804";
            case FREEZE_ACCOUNT -> "10020904";
            case DEACTIVATE_ACCOUNT -> "10021004";
            case LOGOUT_ACCOUNT -> "10021104";
            case ADVANCE_PAYMENT -> "10011208";
            case ADJUSTMENT -> "10011304";
        };
    }

    public String withdrawingCode() {
        return switch (this) {
            case PROFIT -> "10010105";
            case CAPPING -> "10010205";
            case WITHDRAWAL -> "10010305";
            case ADVANCE -> "10010405";
            case DEVICE_DEPOSIT -> "10020505";
            case INACTIVE_ACCOUNT -> "10020605";
            case ZOMBIE_ACCOUNT -> "10020705";
            case NORMAL_ACCOUNT -> "10020805";
            case FREEZE_ACCOUNT -> "10020905";
            case DEACTIVATE_ACCOUNT -> "10021005";
            case LOGOUT_ACCOUNT -> "10021105";
            case ADVANCE_PAYMENT -> "10011209";
            case ADJUSTMENT -> "10011305";
        };
    }
}
