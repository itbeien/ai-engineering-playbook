package cn.itbeien.pay.common.web;

/**
 * 支付系统统一错误码与国际化消息键枚举（严禁业务代码硬编码异常文案）
 *
 * @author 贝恩聊架构
 */
public enum ErrorCode {

    // ===== 0 / 40xxx 通用与安全 =====
    OK(0, "pay.common.ok", "成功"),
    INVALID_PARAM(40001, "pay.common.invalid_param", "参数校验失败"),
    UNAUTHORIZED(40100, "pay.common.unauthorized", "未认证或令牌已失效"),
    FORBIDDEN_TERMINAL(40301, "pay.common.forbidden_terminal", "禁止跨端复用令牌"),
    TENANT_CONTEXT_MISSING(40302, "pay.common.tenant_context_missing", "缺失租户上下文，拒绝执行业务操作"),
    LOCK_PREFIX_EMPTY(40303, "pay.common.lock_prefix_empty", "分布式锁前缀不能为空"),
    LOCK_KEY_INVALID(40304, "pay.common.lock_key_invalid", "分布式锁业务 Key 解析为空，拒绝放行"),
    LOCK_KEY_UNRESOLVED(40305, "pay.common.lock_key_unresolved", "分布式锁 Key 包含未解析表达式: {0}"),

    // ===== 41xxx IAM / 代理 / 审批 / 商户 =====
    AGENT_CYCLE_DETECTED(41001, "pay.iam.agent.cycle_detected", "代理树禁止出现循环引用: childId={0}"),
    AGENT_RATE_LOWER_THAN_PARENT(41002, "pay.iam.agent.rate_lower_than_parent", "下级代理结算费率({0})不得低于上级底价({1})，防止分润倒贴"),
    AGENT_RATE_OUT_OF_RANGE(41003, "pay.iam.agent.rate_out_of_range", "代理商结算费率必须在 0.0020 ~ 0.0060 区间内"),
    APPROVAL_AUDITOR_EMPTY(41004, "pay.iam.approval.auditor_empty", "审核人不能为空"),
    APPROVAL_REJECT_REASON_EMPTY(41005, "pay.iam.approval.reject_reason_empty", "驳回原因不能为空"),
    APPROVAL_ALREADY_FINALIZED(41006, "pay.iam.approval.already_finalized", "审批工单已进入终态({0})，禁止重复操作"),
    MERCHANT_ALREADY_FINALIZED(41007, "pay.iam.merchant.already_finalized", "终态商户({0})禁止再次变更状态"),
    MERCHANT_AUDIT_INCOMPLETE(41008, "pay.iam.merchant.audit_incomplete", "未完成公司初审与终审的商户禁止直接启用"),
    MERCHANT_REALNAME_WAY_UNSUPPORTED(41009, "pay.iam.merchant.realname_way_unsupported", "不支持的实名认证通道编码(仅支持 0微信 / 1支付宝): {0}"),

    // ===== 42xxx 交易 / 订单 / 通道 =====
    INVALID_AMOUNT(42001, "pay.trading.invalid_amount", "交易金额必须 >= 0.02 元"),
    CHANNEL_NOT_REGISTERED(42002, "pay.trading.channel_not_registered", "未注册的支付通道: {0}"),
    ORDER_STATE_INVALID_FOR_PAYING(42003, "pay.trading.order_state_invalid_for_paying", "仅 INIT 订单可转入 PAYING，当前状态: {0}"),
    ORDER_STATE_INVALID_FOR_SUCCESS(42004, "pay.trading.order_state_invalid_for_success", "非法状态流转至 SUCCESS，当前状态: {0}"),
    ORDER_STATE_INVALID_FOR_REFUND(42005, "pay.trading.order_state_invalid_for_refund", "仅支付成功订单允许退款，当前状态: {0}"),
    REFUND_AMOUNT_INVALID(42006, "pay.trading.refund_amount_invalid", "退款金额必须 > 0"),
    REFUND_AMOUNT_EXCEEDED(42007, "pay.trading.refund_amount_exceeded", "累计退款金额超过原单支付金额: orderNo={0}"),
    CHANNEL_NO_AVAILABLE_ROUTE(42008, "pay.trading.channel_no_available_route", "无可用健康支付通道完成路由"),

    // ===== 43xxx 账务 / 分润 / 提现 =====
    PROFIT_CALC_PARAM_INVALID(43001, "pay.settlement.profit_calc_param_invalid", "交易金额必须 > 0 且费率差必须 >= 0"),
    REFUND_PROFIT_PARAM_INVALID(43002, "pay.settlement.refund_profit_param_invalid", "退款金额必须 > 0 且费率差必须 >= 0"),
    LEDGER_ENTRIES_TOO_FEW(43003, "pay.settlement.ledger_entries_too_few", "复式记账分录数必须 >= 2"),
    LEDGER_UNBALANCED(43004, "pay.settlement.ledger_unbalanced", "复式记账借贷不平衡: debit={0}, credit={1}"),
    LEDGER_ENTRY_AMOUNT_INVALID(43005, "pay.settlement.ledger_entry_amount_invalid", "记账分录金额必须 > 0"),
    LEDGER_BIZ_TRADE_NO_EMPTY(43006, "pay.settlement.ledger_biz_trade_no_empty", "确定性业务单号 bizTradeNo 不能为空"),
    LEDGER_BIZ_TYPE_EMPTY(43007, "pay.settlement.ledger_biz_type_empty", "业务类型 bizType 不能为空"),
    DUPLICATE_BIZ_TRADE(43008, "pay.settlement.duplicate_biz_trade", "业务幂等键重复，拒绝重复记账"),
    AGENT_RATE_INVERSION(43009, "pay.settlement.agent_rate_inversion", "检测到代理费率倒贴: agentId={0}"),
    WITHDRAWAL_AMOUNT_INVALID(43010, "pay.settlement.withdrawal_amount_invalid", "提现金额必须 > 0 且大于服务费"),
    WITHDRAWAL_STATE_INVALID_FOR_APPROVE(43011, "pay.settlement.withdrawal_state_invalid_for_approve", "仅待审提现单允许通过，当前状态: {0}"),
    WITHDRAWAL_STATE_INVALID_FOR_REJECT(43012, "pay.settlement.withdrawal_state_invalid_for_reject", "仅待审提现单允许驳回，当前状态: {0}"),
    WITHDRAWAL_STATE_INVALID_FOR_PAYOUT(43013, "pay.settlement.withdrawal_state_invalid_for_payout", "仅审批通过的提现单允许发起打款，当前状态: {0}"),
    WITHDRAWAL_STATE_INVALID_FOR_CALLBACK(43014, "pay.settlement.withdrawal_state_invalid_for_callback", "仅放款中提现单允许回调终态，当前状态: {0}"),

    // ===== 44xxx 硬件终端 TCP =====
    TERMINAL_FRAME_TOO_LARGE(44001, "pay.terminal.frame_too_large", "帧体超过 65535 字节上限"),
    TERMINAL_FRAME_HEADER_INVALID(44002, "pay.terminal.frame_header_invalid", "非法帧头: {0}"),
    TERMINAL_FRAME_FOOTER_INVALID(44003, "pay.terminal.frame_footer_invalid", "非法帧尾: {0}"),
    TERMINAL_COMMAND_UNKNOWN(44004, "pay.terminal.command_unknown", "未知终端 TCP 命令字: {0}"),

    // ===== 45xxx 风控 / 开放平台 =====
    OPENAPI_SECRET_TOO_SHORT(45001, "pay.risk.openapi_secret_too_short", "商户独立密钥长度不得低于 16 位"),
    OPENAPI_SIGN_FAILED(45002, "pay.risk.openapi_sign_failed", "HMAC-SHA256 签名失败"),

    SYSTEM_ERROR(50000, "pay.common.system_error", "系统内部异常");

    private final int code;
    private final String messageKey;
    private final String defaultMessage;

    ErrorCode(int code, String messageKey, String defaultMessage) {
        this.code = code;
        this.messageKey = messageKey;
        this.defaultMessage = defaultMessage;
    }

    public int getCode() {
        return code;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }

    public String getMessage() {
        return PayMessageResolver.resolve(this);
    }
}
