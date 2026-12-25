using System.Windows;
using System.Windows.Media;
using QRCoder;

namespace Zoba.Settings;

internal static class QrImage
{
    /// <summary>Always dark on white, with the white edge included, so phones read it in the dark theme too.</summary>
    public static ImageSource Draw(string text)
    {
        using var data = QRCodeGenerator.GenerateQrCode(text, QRCodeGenerator.ECCLevel.M);
        var rows = data.ModuleMatrix;
        var squares = new GeometryGroup { FillRule = FillRule.Nonzero };
        for (var y = 0; y < rows.Count; y++)
            for (var x = 0; x < rows[y].Count; x++)
                if (rows[y][x]) squares.Children.Add(new RectangleGeometry(new Rect(x, y, 1, 1)));

        var drawing = new DrawingGroup();
        drawing.Children.Add(new GeometryDrawing(Brushes.White, null, new RectangleGeometry(new Rect(0, 0, rows.Count, rows.Count))));
        drawing.Children.Add(new GeometryDrawing(Brushes.Black, null, squares));
        RenderOptions.SetEdgeMode(drawing, EdgeMode.Aliased);
        var image = new DrawingImage(drawing);
        image.Freeze();
        return image;
    }
}
