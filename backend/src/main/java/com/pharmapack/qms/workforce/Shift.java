package com.pharmapack.qms.workforce;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "shifts")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Shift {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "shift_code", nullable = false, unique = true)
    private String shiftCode;
    @Column(name = "shift_name", nullable = false)
    private String shiftName;
    /** HH:mm; the end may be earlier than the start for a night shift. */
    @Column(name = "start_time", nullable = false)
    private String startTime;
    @Column(name = "end_time", nullable = false)
    private String endTime;
}
