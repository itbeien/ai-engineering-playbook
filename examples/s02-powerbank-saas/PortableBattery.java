package cn.itbeien.power.rental.domain.model;

import cn.itbeien.power.common.api.BizException;
import cn.itbeien.power.common.api.ErrorCode;

import java.time.LocalDateTime;

/**
 * 充电宝实体（严格对齐 portable_battery 真实字段与 0~4 电量档位语义）
 * level 档位映射：0=20%、1=40%、2=60%、3=80%、4=100%
 *
 * @author 贝恩聊架构
 */
public class PortableBattery {

    private Long id;
    private String tenantCode;
    private String sn;
    private String deviceId;
    private String agentId;
    private BatteryState state;
    private boolean activeState;
    private LocalDateTime lastActiveTime;
    /** 电量档位：0(20%) / 1(40%) / 2(60%) / 3(80%) / 4(100%) */
    private int level;
    private int notch;
    private String abnormal;
    private int leaseNum;
    private int remainLeaseNum;
    private String loss;
    private String qrCode;

    public PortableBattery() {
    }

    public PortableBattery(String tenantCode, String sn, String deviceId, String agentId, int notch, int level, BatteryState state) {
        if (sn == null || sn.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "battery sn must not be blank");
        }
        if (level < 0 || level > 4) {
            throw new BizException(ErrorCode.BAD_REQUEST, "battery level must be 0..4 (20%..100%)");
        }
        if (notch < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "notch must be >= 0");
        }
        this.tenantCode = tenantCode;
        this.sn = sn.trim();
        this.deviceId = deviceId;
        this.agentId = agentId;
        this.notch = notch;
        this.level = level;
        this.state = state == null ? BatteryState.NORMAL : state;
        this.activeState = true;
        this.lastActiveTime = LocalDateTime.now();
    }

    /** 将 0~4 档位转换为百分比（20/40/60/80/100） */
    public int batteryPercent() {
        return (this.level + 1) * 20;
    }

    /** 是否满足借出条件（在线/正常状态且非低电；若允许低电则 >=0，否则 >=2 即 >=60%） */
    public boolean isRentable(boolean allowLowElectricity) {
        boolean healthyState = (this.state == BatteryState.NORMAL || this.state == BatteryState.ONLINE);
        if (!healthyState) {
            return false;
        }
        return allowLowElectricity ? this.level >= 0 : this.level >= 2;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
    public String getSn() { return sn; }
    public void setSn(String sn) { this.sn = sn; }
    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
    public String getAgentId() { return agentId; }
    public void setAgentId(String agentId) { this.agentId = agentId; }
    public BatteryState getState() { return state; }
    public void setState(BatteryState state) { this.state = state; }
    public boolean isActiveState() { return activeState; }
    public void setActiveState(boolean activeState) { this.activeState = activeState; }
    public LocalDateTime getLastActiveTime() { return lastActiveTime; }
    public void setLastActiveTime(LocalDateTime lastActiveTime) { this.lastActiveTime = lastActiveTime; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public int getNotch() { return notch; }
    public void setNotch(int notch) { this.notch = notch; }
    public String getAbnormal() { return abnormal; }
    public void setAbnormal(String abnormal) { this.abnormal = abnormal; }
    public int getLeaseNum() { return leaseNum; }
    public void setLeaseNum(int leaseNum) { this.leaseNum = leaseNum; }
    public int getRemainLeaseNum() { return remainLeaseNum; }
    public void setRemainLeaseNum(int remainLeaseNum) { this.remainLeaseNum = remainLeaseNum; }
    public String getLoss() { return loss; }
    public void setLoss(String loss) { this.loss = loss; }
    public String getQrCode() { return qrCode; }
    public void setQrCode(String qrCode) { this.qrCode = qrCode; }
}
