package org.example.jpa;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "calculator")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class Calculator {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "class_id")
    private Integer classId;

    @Column(name = "value")
    private Integer value;

    public Calculator(Integer classId, Integer value) {
        this.classId = classId;
        this.value = value;
    }
}
