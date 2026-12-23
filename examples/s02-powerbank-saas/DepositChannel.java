package cn.itbeien.power.rental.domain.model;

/**
 * 信用免押通道枚举（真实支持微信支付分 V3 与支付宝线上资金预授权）
 *
 * @author 贝恩聊架构
 */
public enum DepositChannel {
    WECHAT_PAY_SCORE,
    ALIPAY_PRE_AUTH
}
