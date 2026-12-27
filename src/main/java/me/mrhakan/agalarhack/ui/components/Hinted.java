package me.mrhakan.agalarhack.ui.components;

/** A control that is told what it is for by the line it is on, and reads that out. It is shown at the foot of the window. */
interface Hinted {
    void explain(String help);
}
