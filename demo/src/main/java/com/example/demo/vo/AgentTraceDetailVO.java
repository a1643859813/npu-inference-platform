package com.example.demo.vo;

import java.util.List;

public class AgentTraceDetailVO {

    private AgentTraceVO trace;
    private List<AgentTraceStepVO> steps;

    public AgentTraceDetailVO(AgentTraceVO trace, List<AgentTraceStepVO> steps) {
        this.trace = trace;
        this.steps = steps;
    }

    public AgentTraceVO getTrace() { return trace; }
    public List<AgentTraceStepVO> getSteps() { return steps; }
}
